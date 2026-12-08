package com.lsb.portal.leave.controller;

import com.lsb.portal.leave.dto.BalanceOverrideRequest;
import com.lsb.portal.leave.dto.BalanceResponse;
import com.lsb.portal.leave.dto.EmployeeDto;
import com.lsb.portal.leave.entity.LeaveBalance;
import com.lsb.portal.leave.exception.NotFoundException;
import com.lsb.portal.leave.exception.ServiceUnavailableException;
import com.lsb.portal.leave.service.EmployeeLookup;
import com.lsb.portal.leave.service.LeaveBalanceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Year;
import java.util.List;
import java.util.Map;

// Leave balances: entitled / used / pending / remaining per leave type and year.
@RestController
@RequestMapping("/api/leaves/balances")
@Tag(name = "Leave balances")
@RequiredArgsConstructor
public class LeaveBalanceController {

    private final LeaveBalanceService balances;
    private final EmployeeLookup employees;

    @GetMapping("/me")
    @PreAuthorize("hasRole('EMPLOYEE')")
    @Operation(summary = "My balance for a year (default: this year)")
    public List<BalanceResponse> mine(@RequestParam(required = false) Integer year) {
        EmployeeDto me = employees.me();
        if (!me.isKnown()) {
            throw new ServiceUnavailableException("employee-service is unavailable, try again later");
        }
        return balances.summary(me, yearOrNow(year));
    }

    @GetMapping
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "Every employee's balance for a year")
    public List<BalanceResponse> everyone(@RequestParam(required = false) Integer year) {
        return balances.everyone(yearOrNow(year));
    }

    @GetMapping("/employees/{employeeId}")
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "One employee's balance for a year")
    public List<BalanceResponse> ofEmployee(@PathVariable Long employeeId,
                                            @RequestParam(required = false) Integer year) {
        EmployeeDto employee = employees.employee(employeeId);
        if (!employee.isKnown()) {
            throw new NotFoundException("Employee " + employeeId + " not found (or employee-service is down)");
        }
        return balances.summary(employee, yearOrNow(year));
    }

    @PostMapping("/initialize")
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "Store the calculated entitlement of every employee for a year (keeps manual values)")
    public Map<String, Object> initialize(@RequestParam int year) {
        return Map.of("year", year, "balancesWritten", balances.initialize(year));
    }

    @PutMapping("/{employeeId}/{year}/{type}")
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "Set one entitlement by hand (initialize won't overwrite it)")
    public Map<String, Object> override(@PathVariable Long employeeId, @PathVariable int year,
                                        @PathVariable String type,
                                        @Valid @RequestBody BalanceOverrideRequest request) {
        LeaveBalance saved = balances.override(employeeId, type, year, request.entitledDays());
        return Map.of("employeeId", saved.getEmployeeId(), "year", saved.getYear(),
                "type", saved.getLeaveTypeCode(), "entitledDays", saved.getEntitledDays(), "manuallySet", true);
    }

    @DeleteMapping("/{year}")
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "Forget the stored balances of a year (they are calculated on the fly again)")
    public Map<String, Object> reset(@PathVariable int year) {
        return Map.of("year", year, "balancesDeleted", balances.reset(year));
    }

    private static int yearOrNow(Integer year) {
        return year == null ? Year.now().getValue() : year;
    }
}
