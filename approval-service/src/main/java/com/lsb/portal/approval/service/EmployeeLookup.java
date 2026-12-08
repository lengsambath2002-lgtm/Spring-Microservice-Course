package com.lsb.portal.approval.service;

import com.lsb.portal.approval.client.EmployeeClient;
import com.lsb.portal.approval.dto.EmployeeDto;
import com.lsb.portal.approval.dto.EmployeePage;
import com.lsb.portal.approval.exception.BadRequestException;
import com.lsb.portal.approval.exception.ServiceUnavailableException;
import feign.FeignException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// Calls to employee-service (Retry + CircuitBreaker). Down → 503: approvals can't guess who approves.
@Slf4j
@Service
@RequiredArgsConstructor
public class EmployeeLookup {

    private static final String EMPLOYEE_SERVICE = "employee-service";

    private final EmployeeClient client;

    @Retry(name = EMPLOYEE_SERVICE, fallbackMethod = "meFallback")
    @CircuitBreaker(name = EMPLOYEE_SERVICE)
    public EmployeeDto me() {
        return client.me();
    }

    // empty = no such employee
    @Retry(name = EMPLOYEE_SERVICE, fallbackMethod = "employeeFallback")
    @CircuitBreaker(name = EMPLOYEE_SERVICE)
    public Optional<EmployeeDto> employee(Long id) {
        return Optional.of(client.getEmployee(id));
    }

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

    private EmployeeDto meFallback(Throwable ex) {
        if (ex instanceof FeignException.NotFound) {
            throw new BadRequestException("Your account is not linked to an employee profile");
        }
        throw unavailable(ex);
    }

    private Optional<EmployeeDto> employeeFallback(Long id, Throwable ex) {
        if (ex instanceof FeignException.NotFound) {
            return Optional.empty();
        }
        throw unavailable(ex);
    }

    private List<EmployeeDto> allFallback(Throwable ex) {
        throw unavailable(ex);
    }

    private static RuntimeException unavailable(Throwable ex) {
        if (ex instanceof FeignException.Unauthorized || ex instanceof FeignException.Forbidden) {
            return (FeignException) ex;
        }
        log.warn("employee-service unavailable: {}", ex.toString());
        return new ServiceUnavailableException("employee-service is unavailable, try again later");
    }
}
