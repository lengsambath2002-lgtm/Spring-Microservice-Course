package com.lsb.portal.payroll.service;

import com.lsb.portal.payroll.client.EmployeeClient;
import com.lsb.portal.payroll.client.LeaveClient;
import com.lsb.portal.payroll.client.OvertimeClient;
import com.lsb.portal.payroll.dto.EmployeeDto;
import com.lsb.portal.payroll.dto.EmployeePage;
import com.lsb.portal.payroll.dto.HolidayDto;
import com.lsb.portal.payroll.dto.OvertimeDto;
import com.lsb.portal.payroll.exception.ServiceUnavailableException;
import feign.FeignException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

// Every remote read (Retry + CircuitBreaker). No silent fallback: a payroll with missing data would be wrong,
// so HR gets a clear 503 instead. A 401/403 of the other service is passed on.
@Slf4j
@Service
@RequiredArgsConstructor
public class RemoteData {

    private final EmployeeClient employeeClient;
    private final OvertimeClient overtimeClient;
    private final LeaveClient leaveClient;

    @Retry(name = "employee-service", fallbackMethod = "employeesFallback")
    @CircuitBreaker(name = "employee-service")
    public List<EmployeeDto> employees() {
        List<EmployeeDto> result = new ArrayList<>();
        int page = 0;
        EmployeePage current;
        do {
            current = employeeClient.getEmployees(page++, 200);
            if (current.content() != null) {
                result.addAll(current.content());
            }
        } while (!current.isLast());
        return result;
    }

    @Retry(name = "overtime-service", fallbackMethod = "overtimeFallback")
    @CircuitBreaker(name = "overtime-service")
    public List<OvertimeDto> approvedOvertime(LocalDate from, LocalDate to) {
        return overtimeClient.search("APPROVED", from.toString(), to.toString());
    }

    @Retry(name = "leave-service", fallbackMethod = "holidaysFallback")
    @CircuitBreaker(name = "leave-service")
    public List<HolidayDto> holidays(int year) {
        return leaveClient.holidays(year);
    }

    private List<EmployeeDto> employeesFallback(Throwable ex) {
        throw unavailable("employee-service", ex);
    }

    private List<OvertimeDto> overtimeFallback(LocalDate from, LocalDate to, Throwable ex) {
        throw unavailable("overtime-service", ex);
    }

    private List<HolidayDto> holidaysFallback(int year, Throwable ex) {
        throw unavailable("leave-service", ex);
    }

    private static RuntimeException unavailable(String service, Throwable ex) {
        if (ex instanceof FeignException.Unauthorized || ex instanceof FeignException.Forbidden) {
            return (FeignException) ex;
        }
        log.warn("{} unavailable: {}", service, ex.toString());
        return new ServiceUnavailableException(service + " is unavailable, try again later");
    }
}
