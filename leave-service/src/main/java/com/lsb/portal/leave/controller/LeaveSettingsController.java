package com.lsb.portal.leave.controller;

import com.lsb.portal.leave.dto.HolidayRequest;
import com.lsb.portal.leave.dto.HolidayResponse;
import com.lsb.portal.leave.dto.LeavePolicyDto;
import com.lsb.portal.leave.dto.LeaveTypeRequest;
import com.lsb.portal.leave.dto.LeaveTypeResponse;
import com.lsb.portal.leave.service.LeavePolicyService;
import com.lsb.portal.leave.service.LeaveTypeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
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

import java.time.Year;
import java.util.List;

// The company's leave rules. Everyone can read them; only HR_ADMIN changes them.
// Changes apply at once to new requests, no redeploy (the rules are rows, not code).
@RestController
@RequestMapping("/api/leaves")
@Tag(name = "Leave settings (HR)")
@RequiredArgsConstructor
public class LeaveSettingsController {

    private final LeaveTypeService types;
    private final LeavePolicyService policies;

    // ---------- leave types ----------

    @GetMapping("/types")
    @PreAuthorize("hasRole('EMPLOYEE')")
    @Operation(summary = "Leave types that can be requested (?all=true also lists inactive ones)")
    public List<LeaveTypeResponse> types(@RequestParam(defaultValue = "false") boolean all) {
        return types.list(all).stream().map(LeaveTypeResponse::from).toList();
    }

    @PutMapping("/types/{code}")
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "Create or change a leave type: days per year, limits, approval levels, HR approval")
    public LeaveTypeResponse saveType(@PathVariable String code, @Valid @RequestBody LeaveTypeRequest request) {
        return LeaveTypeResponse.from(types.save(code, request));
    }

    @DeleteMapping("/types/{code}")
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "Deactivate a leave type (kept for old requests, can't be requested any more)")
    public LeaveTypeResponse deactivateType(@PathVariable String code) {
        return LeaveTypeResponse.from(types.deactivate(code));
    }

    // ---------- policy ----------

    @GetMapping("/policy")
    @PreAuthorize("hasRole('EMPLOYEE')")
    @Operation(summary = "Company leave policy: weekend days, seniority bonus, proration for new hires")
    public LeavePolicyDto policy() {
        return LeavePolicyDto.from(policies.get());
    }

    @PutMapping("/policy")
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "Change the company leave policy")
    public LeavePolicyDto updatePolicy(@Valid @RequestBody LeavePolicyDto request) {
        return LeavePolicyDto.from(policies.update(request));
    }

    // ---------- holidays ----------

    @GetMapping("/holidays")
    @PreAuthorize("hasRole('EMPLOYEE')")
    @Operation(summary = "Holidays of a year (default: this year); they are not counted as leave days")
    public List<HolidayResponse> holidays(@RequestParam(required = false) Integer year) {
        int y = year == null ? Year.now().getValue() : year;
        return policies.holidays(y).stream().map(HolidayResponse::from).toList();
    }

    @PostMapping("/holidays")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "Add a holiday")
    public HolidayResponse addHoliday(@Valid @RequestBody HolidayRequest request) {
        return HolidayResponse.from(policies.addHoliday(request));
    }

    @DeleteMapping("/holidays/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "Remove a holiday")
    public void deleteHoliday(@PathVariable Long id) {
        policies.deleteHoliday(id);
    }
}
