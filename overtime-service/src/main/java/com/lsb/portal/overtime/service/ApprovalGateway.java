package com.lsb.portal.overtime.service;

import com.lsb.portal.overtime.client.ApprovalClient;
import com.lsb.portal.overtime.dto.ApprovalSnapshot;
import com.lsb.portal.overtime.dto.CreateApprovalRequest;
import com.lsb.portal.overtime.dto.DecisionRequest;
import com.lsb.portal.overtime.exception.BadRequestException;
import com.lsb.portal.overtime.exception.ConflictException;
import com.lsb.portal.overtime.exception.ForbiddenException;
import com.lsb.portal.overtime.exception.NotFoundException;
import com.lsb.portal.overtime.exception.ServiceUnavailableException;
import feign.FeignException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Every call to approval-service goes through here.
// - create: retried (same overtime = same approval); if approval-service is down the request fails with 503
//   and nothing is saved (like when employee-service is down).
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
    public ApprovalSnapshot create(CreateApprovalRequest request) {
        return client.create(request);
    }

    private ApprovalSnapshot createFallback(CreateApprovalRequest request, Throwable ex) {
        if (ex instanceof FeignException fe && fe.status() >= 400 && fe.status() < 500) {
            throw translate(fe);
        }
        throw RemoteFailures.unavailable(APPROVAL_SERVICE, ex);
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

    // Best effort: the overtime is already cancelled here. If this fails, approval-service still asks us
    // (approval-check) before the final approval, and we answer 409 because the request is not pending.
    public void cancel(Long approvalId) {
        try {
            client.cancel(approvalId);
        } catch (RuntimeException ex) {
            log.warn("Could not cancel approval {} ({}); it will be refused at its final step", approvalId, ex.toString());
        }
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
