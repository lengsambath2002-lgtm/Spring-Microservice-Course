package com.lsb.portal.payroll.controller;

import com.lsb.portal.payroll.dto.PayrollPolicyDto;
import com.lsb.portal.payroll.dto.WorkingDaysBatchRequest;
import com.lsb.portal.payroll.dto.WorkingDaysDto;
import com.lsb.portal.payroll.dto.WorkingDaysRequest;
import com.lsb.portal.payroll.service.PayrollPolicyService;
import com.lsb.portal.payroll.service.WorkingDaysService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Year;
import java.util.List;

// Payroll is confidential: everything is HR_ADMIN only.
@RestController
@RequestMapping("/api/payroll")
@Tag(name = "Payroll settings")
@PreAuthorize("hasRole('HR_ADMIN')")
@RequiredArgsConstructor
public class PayrollSettingsController {

    private final PayrollPolicyService policies;
    private final WorkingDaysService workingDays;

    @GetMapping("/policy")
    @Operation(summary = "The overtime-pay rules (multipliers, paid-hour caps, meal fees, special holidays)")
    public PayrollPolicyDto policy() {
        return PayrollPolicyDto.from(policies.get());
    }

    @PutMapping("/policy")
    public PayrollPolicyDto updatePolicy(@Valid @RequestBody PayrollPolicyDto request) {
        return PayrollPolicyDto.from(policies.update(request));
    }

    @GetMapping("/working-days")
    @Operation(summary = "Working days of the 12 months of a year (configured = false: the policy default)")
    public List<WorkingDaysDto> year(@RequestParam(required = false) Integer year) {
        return workingDays.year(year == null ? Year.now().getValue() : year);
    }

    @GetMapping("/working-days/{year}/{month}")
    public WorkingDaysDto month(@PathVariable int year, @PathVariable int month) {
        return workingDays.get(year, month);
    }

    @PutMapping("/working-days/{year}/{month}")
    public WorkingDaysDto set(@PathVariable int year, @PathVariable int month, @Valid @RequestBody WorkingDaysRequest request) {
        return workingDays.set(year, month, request.workingDays());
    }

    @PutMapping("/working-days")
    @Operation(summary = "Several months of one year at once")
    public List<WorkingDaysDto> setMany(@Valid @RequestBody WorkingDaysBatchRequest request) {
        return workingDays.setMany(request);
    }

    @DeleteMapping("/working-days/{year}/{month}")
    @Operation(summary = "Back to the policy default")
    public WorkingDaysDto reset(@PathVariable int year, @PathVariable int month) {
        return workingDays.reset(year, month);
    }
}
