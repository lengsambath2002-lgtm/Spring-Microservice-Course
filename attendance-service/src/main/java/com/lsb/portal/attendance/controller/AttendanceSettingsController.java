package com.lsb.portal.attendance.controller;

import com.lsb.portal.attendance.dto.AttendancePolicyDto;
import com.lsb.portal.attendance.dto.ExceptionRequest;
import com.lsb.portal.attendance.dto.ExceptionResponse;
import com.lsb.portal.attendance.dto.OfficeLocationRequest;
import com.lsb.portal.attendance.dto.OfficeLocationResponse;
import com.lsb.portal.attendance.dto.ScanKeyRequest;
import com.lsb.portal.attendance.dto.ScheduleAssignRequest;
import com.lsb.portal.attendance.dto.WorkScheduleRequest;
import com.lsb.portal.attendance.dto.WorkScheduleResponse;
import com.lsb.portal.attendance.service.AttendanceExceptionService;
import com.lsb.portal.attendance.service.AttendancePolicyService;
import com.lsb.portal.attendance.service.OfficeLocationService;
import com.lsb.portal.attendance.service.WorkScheduleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

// The rules HR edits at runtime. Everyone may read the policy, schedules and offices; only HR changes them.
@RestController
@RequestMapping("/api/attendance")
@Tag(name = "Attendance rules")
@RequiredArgsConstructor
public class AttendanceSettingsController {

    private final AttendancePolicyService policies;
    private final WorkScheduleService schedules;
    private final OfficeLocationService locations;
    private final AttendanceExceptionService exceptions;

    // ---------- policy ----------

    @GetMapping("/policy")
    @PreAuthorize("hasRole('EMPLOYEE')")
    @Operation(summary = "The company's attendance rules")
    public AttendancePolicyDto policy() {
        return AttendancePolicyDto.from(policies.get());
    }

    @PutMapping("/policy")
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "Change the rules: grace minutes, check-out cut-off, device and location checks...")
    public AttendancePolicyDto updatePolicy(@Valid @RequestBody AttendancePolicyDto request) {
        return AttendancePolicyDto.from(policies.update(request));
    }

    @PutMapping("/policy/scan-key")
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "Set the office QR scan key (empty = no key needed). Stored hashed.")
    public AttendancePolicyDto scanKey(@Valid @RequestBody ScanKeyRequest request) {
        return AttendancePolicyDto.from(policies.setScanKey(request.scanKey()));
    }

    // ---------- work schedules ----------

    @GetMapping("/schedules")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public List<WorkScheduleResponse> schedules() {
        return schedules.list().stream().map(WorkScheduleResponse::from).toList();
    }

    @PostMapping("/schedules")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('HR_ADMIN')")
    public WorkScheduleResponse createSchedule(@Valid @RequestBody WorkScheduleRequest request) {
        return WorkScheduleResponse.from(schedules.create(request));
    }

    @PutMapping("/schedules/{id}")
    @PreAuthorize("hasRole('HR_ADMIN')")
    public WorkScheduleResponse updateSchedule(@PathVariable Long id, @Valid @RequestBody WorkScheduleRequest request) {
        return WorkScheduleResponse.from(schedules.update(id, request));
    }

    @DeleteMapping("/schedules/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('HR_ADMIN')")
    public void deleteSchedule(@PathVariable Long id) {
        schedules.delete(id);
    }

    @PutMapping("/schedules/{id}/assign")
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "Give several employees this schedule")
    public Map<String, Integer> assign(@PathVariable Long id, @Valid @RequestBody ScheduleAssignRequest request) {
        return Map.of("assigned", schedules.assign(id, request.employeeIds()));
    }

    // ---------- office locations ----------

    @GetMapping("/locations")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public List<OfficeLocationResponse> locations() {
        return locations.list().stream().map(OfficeLocationResponse::from).toList();
    }

    @PostMapping("/locations")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('HR_ADMIN')")
    public OfficeLocationResponse createLocation(@Valid @RequestBody OfficeLocationRequest request) {
        return OfficeLocationResponse.from(locations.create(request));
    }

    @PutMapping("/locations/{id}")
    @PreAuthorize("hasRole('HR_ADMIN')")
    public OfficeLocationResponse updateLocation(@PathVariable Long id, @Valid @RequestBody OfficeLocationRequest request) {
        return OfficeLocationResponse.from(locations.update(id, request));
    }

    @DeleteMapping("/locations/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('HR_ADMIN')")
    public void deleteLocation(@PathVariable Long id) {
        locations.delete(id);
    }

    // ---------- exceptions (excused days) ----------

    @GetMapping("/exceptions")
    @PreAuthorize("hasRole('HR_ADMIN')")
    public List<ExceptionResponse> exceptions(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                              @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return exceptions.list(from, to).stream().map(ExceptionResponse::from).toList();
    }

    @PostMapping("/exceptions")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "Excuse an employee's days (business trip, training...)")
    public ExceptionResponse createException(@Valid @RequestBody ExceptionRequest request, Authentication auth) {
        return ExceptionResponse.from(exceptions.create(request, auth.getName()));
    }

    @DeleteMapping("/exceptions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('HR_ADMIN')")
    public void deleteException(@PathVariable Long id) {
        exceptions.delete(id);
    }
}
