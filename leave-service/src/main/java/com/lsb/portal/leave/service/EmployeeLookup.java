package com.lsb.portal.leave.service;

import com.lsb.portal.leave.client.EmployeeClient;
import com.lsb.portal.leave.dto.EmployeeDto;
import com.lsb.portal.leave.dto.EmployeePage;
import com.lsb.portal.leave.exception.BadRequestException;
import com.lsb.portal.leave.exception.ServiceUnavailableException;
import feign.FeignException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

// Topic 12 (Resilience4j): every call to employee-service goes through here.
//
//   Retry ( CircuitBreaker ( Feign call ) )
//
// - Retry: a short network glitch → try again (3 attempts, config-repo/leave-service.yml).
// - CircuitBreaker: if most recent calls failed, stop calling for 10s (OPEN) and fail fast.
// - fallbackMethod: instead of an error, return EmployeeDto.unknown() → the leave is still saved
//   as PENDING and its approval is started later. The portal keeps working (feature F8).
// A 404 is a real answer ("no such employee"), so it is NOT a failure: it is rethrown, not hidden.
@Slf4j
@Service
@RequiredArgsConstructor
public class EmployeeLookup {

    private static final String EMPLOYEE_SERVICE = "employee-service";   // = resilience4j.*.instances.<name>

    private final EmployeeClient client;

    @Retry(name = EMPLOYEE_SERVICE, fallbackMethod = "meFallback")
    @CircuitBreaker(name = EMPLOYEE_SERVICE)
    public EmployeeDto me() {
        return client.me();
    }

    @Retry(name = EMPLOYEE_SERVICE, fallbackMethod = "employeeFallback")
    @CircuitBreaker(name = EMPLOYEE_SERVICE)
    public EmployeeDto employee(Long id) {
        return client.getEmployee(id);
    }

    private EmployeeDto employeeFallback(Long id, Throwable ex) {
        if (ex instanceof FeignException.NotFound) {
            return EmployeeDto.unknown();
        }
        rethrowIfForbidden(ex);
        log.warn("employee-service unavailable ({}), employee {} unknown for now", ex.toString(), id);
        return EmployeeDto.unknown();
    }

    // Every employee (all pages). No silent fallback here: HR asked for a bulk job,
    // so if employee-service is down they get a clear 503 instead of a half-done result.
    @Retry(name = EMPLOYEE_SERVICE, fallbackMethod = "allFallback")
    @CircuitBreaker(name = EMPLOYEE_SERVICE)
    public List<EmployeeDto> all() {
        List<EmployeeDto> result = new ArrayList<>();
        int page = 0;
        EmployeePage current;
        do {
            current = client.getEmployees(page++, 200);
            if (current.content() != null) {
                result.addAll(current.content());
            }
        } while (!current.isLast());
        return result;
    }

    // Fallbacks: same parameters + the exception, same return type.
    private List<EmployeeDto> allFallback(Throwable ex) {
        rethrowIfForbidden(ex);
        log.warn("Could not list employees: {}", ex.toString());
        throw new ServiceUnavailableException("employee-service is unavailable, try again later");
    }

    private EmployeeDto meFallback(Throwable ex) {
        if (ex instanceof FeignException.NotFound) {
            throw new BadRequestException("Your account is not linked to an employee profile");
        }
        rethrowIfForbidden(ex);
        log.warn("employee-service unavailable ({}), continuing without employee info", ex.toString());
        return EmployeeDto.unknown();
    }

    private static void rethrowIfForbidden(Throwable ex) {
        if (ex instanceof FeignException.Unauthorized || ex instanceof FeignException.Forbidden) {
            throw (FeignException) ex;
        }
    }
}
