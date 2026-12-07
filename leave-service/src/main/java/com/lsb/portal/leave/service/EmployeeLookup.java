package com.lsb.portal.leave.service;

import com.lsb.portal.leave.client.EmployeeClient;
import com.lsb.portal.leave.dto.EmployeeDto;
import com.lsb.portal.leave.exception.BadRequestException;
import feign.FeignException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

// Topic 12 (Resilience4j): every call to employee-service goes through here.
//
//   Retry ( CircuitBreaker ( Feign call ) )
//
// - Retry: a short network glitch → try again (3 attempts, config-repo/leave-service.yml).
// - CircuitBreaker: if most recent calls failed, stop calling for 10s (OPEN) and fail fast.
// - fallbackMethod: instead of an error, return EmployeeDto.unknown() → the leave is still saved
//   as PENDING and the manager is worked out later. The portal keeps working (feature F8).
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

    @Retry(name = EMPLOYEE_SERVICE, fallbackMethod = "managerFallback")
    @CircuitBreaker(name = EMPLOYEE_SERVICE)
    public EmployeeDto managerOf(Long employeeId) {
        return client.getManager(employeeId);
    }

    // Fallbacks: same parameters + the exception, same return type.
    private EmployeeDto meFallback(Throwable ex) {
        if (ex instanceof FeignException.NotFound) {
            throw new BadRequestException("Your account is not linked to an employee profile");
        }
        rethrowIfForbidden(ex);
        log.warn("employee-service unavailable ({}), continuing without employee info", ex.toString());
        return EmployeeDto.unknown();
    }

    private EmployeeDto managerFallback(Long employeeId, Throwable ex) {
        if (ex instanceof FeignException.NotFound) {
            return EmployeeDto.unknown();                      // the employee has no manager
        }
        rethrowIfForbidden(ex);
        log.warn("employee-service unavailable ({}), manager of {} resolved later", ex.toString(), employeeId);
        return EmployeeDto.unknown();
    }

    private static void rethrowIfForbidden(Throwable ex) {
        if (ex instanceof FeignException.Unauthorized || ex instanceof FeignException.Forbidden) {
            throw (FeignException) ex;
        }
    }
}
