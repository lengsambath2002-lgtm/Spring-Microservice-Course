package com.lsb.portal.attendance.controller;

import com.lsb.portal.attendance.dto.AttendanceReport;
import com.lsb.portal.attendance.dto.CorrectionRequest;
import com.lsb.portal.attendance.dto.DayRecord;
import com.lsb.portal.attendance.dto.EmployeeDto;
import com.lsb.portal.attendance.dto.EmployeeSettingRequest;
import com.lsb.portal.attendance.dto.EmployeeSettingResponse;
import com.lsb.portal.attendance.dto.EmployeeTotals;
import com.lsb.portal.attendance.dto.ScanRequest;
import com.lsb.portal.attendance.dto.ScanResponse;
import com.lsb.portal.attendance.entity.ScanType;
import com.lsb.portal.attendance.service.AttendancePolicyService;
import com.lsb.portal.attendance.service.AttendanceService;
import com.lsb.portal.attendance.service.EmployeeLookup;
import com.lsb.portal.attendance.service.WorkScheduleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/attendance")
@Tag(name = "Attendance")
@RequiredArgsConstructor
public class AttendanceController {

    private final AttendanceService service;
    private final AttendancePolicyService policies;
    private final WorkScheduleService schedules;
    private final EmployeeLookup employees;

    @PostMapping("/check-in")
    @PreAuthorize("hasRole('EMPLOYEE')")
    @Operation(summary = "Check in from a registered device inside an office zone")
    public ScanResponse checkIn(@Valid @RequestBody ScanRequest request) {
        return service.scan(ScanType.CHECK_IN, request);
    }

    @PostMapping("/check-out")
    @PreAuthorize("hasRole('EMPLOYEE')")
    @Operation(summary = "Check out (same rules as check-in)")
    public ScanResponse checkOut(@Valid @RequestBody ScanRequest request) {
        return service.scan(ScanType.CHECK_OUT, request);
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('EMPLOYEE')")
    @Operation(summary = "My days and totals, e.g. ?from=2027-01-01&to=2027-01-31 (default: this month so far)")
    public AttendanceReport mine(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                 @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        LocalDate today = policies.today(policies.get());
        return service.myReport(from == null ? today.withDayOfMonth(1) : from, to == null ? today : to);
    }

    @GetMapping("/me/settings")
    @PreAuthorize("hasRole('EMPLOYEE')")
    @Operation(summary = "My work schedule and device rules")
    public EmployeeSettingResponse mySettings() {
        EmployeeDto me = employees.me();
        return schedules.describe(me.id(), me.workTypeOrDefault());
    }

    @GetMapping("/report")
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "Totals of every active employee for a period")
    public List<EmployeeTotals> report(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                       @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.companyReport(from, to);
    }

    @GetMapping("/employees/{id}")
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "One employee's days and totals")
    public AttendanceReport employee(@PathVariable Long id,
                                     @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                     @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.employeeReport(id, from, to);
    }

    @PutMapping("/employees/{id}/days/{date}")
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "Correct a day: add HR check-in / check-out times (they win over device scans)")
    public DayRecord correct(@PathVariable Long id,
                             @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                             @Valid @RequestBody CorrectionRequest request, Authentication auth) {
        return service.correct(id, date, request, auth.getName());
    }

    @GetMapping("/employees/{id}/settings")
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "An employee's schedule, multi-device and location settings")
    public EmployeeSettingResponse settings(@PathVariable Long id) {
        return schedules.describe(id, employees.employee(id).workTypeOrDefault());
    }

    @PutMapping("/employees/{id}/settings")
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "Set an employee's schedule (null = default of their work type), multi-device, location exemption")
    public EmployeeSettingResponse saveSettings(@PathVariable Long id, @RequestBody EmployeeSettingRequest request) {
        EmployeeDto employee = employees.employee(id);
        schedules.saveSetting(id, request);
        return schedules.describe(id, employee.workTypeOrDefault());
    }
}
