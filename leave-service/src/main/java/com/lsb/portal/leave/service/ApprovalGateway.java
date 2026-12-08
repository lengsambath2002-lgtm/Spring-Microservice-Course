package com.lsb.portal.leave.service;

import com.lsb.portal.leave.client.ApprovalClient;
import com.lsb.portal.leave.dto.ApprovalSnapshot;
import com.lsb.portal.leave.dto.CreateApprovalRequest;
import com.lsb.portal.leave.dto.DecisionRequest;
import com.lsb.portal.leave.exception.BadRequestException;
import com.lsb.portal.leave.exception.ConflictException;
import com.lsb.portal.leave.exception.ForbiddenException;
import com.lsb.portal.leave.exception.NotFoundException;
import com.lsb.portal.leave.exception.ServiceUnavailableException;
import feign.FeignException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Every call to approval-service goes through here.
// - create: retried (approval-service returns the same approval for the same leave), and if approval-service
//   is down the leave is still saved: its approval is started later (stage WAITING_APPROVER_LOOKUP).
// - approve / reject / cancel: not retried; approval-service's 4xx answers keep their status and message.
@Slf4j
@Service
@RequiredArgsConstructor
public class ApprovalGateway {

    static final String APPROVAL_SERVICE = "approval-service";
    private static final Pattern DETAIL = Pattern.compile("\"detail\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");

    private final ApprovalClient client;

    @Retry(name = APPROVAL_SERVICE, fallbackMethod = "createFallback")
    @CircuitBreaker(name = APPROVAL_SERVICE)
    public Optional<ApprovalSnapshot> create(CreateApprovalRequest request) {
        return Optional.of(client.create(request));
    }

    private Optional<ApprovalSnapshot> createFallback(CreateApprovalRequest request, Throwable ex) {
        if (ex instanceof FeignException fe && isClientError(fe)) {
            throw translate(fe);
        }
        log.warn("approval-service unavailable ({}), approval of leave {} started later", ex.toString(),
                request.referenceId());
        return Optional.empty();
    }

    public ApprovalSnapshot approve(Long approvalId, String note) {
        try {
            return client.approve(approvalId, new DecisionRequest(note));
        } catch (FeignException ex) {
            throw translate(ex);
        }
    }

    public ApprovalSnapshot reject(Long approvalId, String note) {
        try {
            return client.reject(approvalId, new DecisionRequest(note));
        } catch (FeignException ex) {
            throw translate(ex);
        }
    }

    // Best effort: the leave is already cancelled here. If this fails, approval-service still asks us
    // (approval-check) before the final approval, and we answer 409 because the leave is not pending.
    public void cancel(Long approvalId) {
        try {
            client.cancel(approvalId);
        } catch (RuntimeException ex) {
            log.warn("Could not cancel approval {} ({}); it will be refused at its final step", approvalId, ex.toString());
        }
    }

    private static boolean isClientError(FeignException ex) {
        return ex.status() >= 400 && ex.status() < 500;
    }

    static RuntimeException translate(FeignException ex) {
        String detail = detail(ex);
        return switch (ex.status()) {
            case 400 -> new BadRequestException(detail);
            case 401 -> ex;
            case 403 -> new ForbiddenException(detail);
            case 404 -> new NotFoundException(detail);
            case 409 -> new ConflictException(detail);
            default -> {
                log.warn("approval-service call failed: {}", ex.toString());
                yield new ServiceUnavailableException(ex.status() == 503 && detail != null
                        ? detail : "approval-service is unavailable, try again later");
            }
        };
    }

    private static String detail(FeignException ex) {
        String body = ex.contentUTF8();
        if (body != null) {
            Matcher m = DETAIL.matcher(body);
            if (m.find()) {
                return m.group(1).replace("\\\"", "\"");
            }
        }
        return "approval-service answered " + ex.status();
    }
}
