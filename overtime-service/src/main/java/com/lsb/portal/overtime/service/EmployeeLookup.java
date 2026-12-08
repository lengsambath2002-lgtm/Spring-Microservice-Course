package com.lsb.portal.overtime.service;

import com.lsb.portal.overtime.client.EmployeeClient;
import com.lsb.portal.overtime.dto.EmployeeDto;
import com.lsb.portal.overtime.dto.EmployeePage;
import com.lsb.portal.overtime.exception.BadRequestException;
import com.lsb.portal.overtime.exception.NotFoundException;
import feign.FeignException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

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

    @Retry(name = EMPLOYEE_SERVICE, fallbackMethod = "employeeFallback")
    @CircuitBreaker(name = EMPLOYEE_SERVICE)
    public EmployeeDto employee(Long id) {
        return client.getEmployee(id);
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
        throw RemoteFailures.unavailable(EMPLOYEE_SERVICE, ex);
    }

    private EmployeeDto employeeFallback(Long id, Throwable ex) {
        if (ex instanceof FeignException.NotFound) {
            throw new NotFoundException("Employee " + id + " not found");
        }
        throw RemoteFailures.unavailable(EMPLOYEE_SERVICE, ex);
    }

    private List<EmployeeDto> allFallback(Throwable ex) {
        throw RemoteFailures.unavailable(EMPLOYEE_SERVICE, ex);
    }
}
