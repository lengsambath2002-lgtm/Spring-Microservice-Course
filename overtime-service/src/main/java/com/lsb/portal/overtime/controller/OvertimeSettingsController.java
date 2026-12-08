package com.lsb.portal.overtime.controller;

import com.lsb.portal.overtime.dto.CategoryAssignRequest;
import com.lsb.portal.overtime.dto.CategoryRequest;
import com.lsb.portal.overtime.dto.CategoryResponse;
import com.lsb.portal.overtime.dto.EmployeeCategoryResponse;
import com.lsb.portal.overtime.dto.LimitOverrideRequest;
import com.lsb.portal.overtime.dto.MonthSummary;
import com.lsb.portal.overtime.dto.OvertimePolicyDto;
import com.lsb.portal.overtime.service.CategoryService;
import com.lsb.portal.overtime.service.EmployeeLookup;
import com.lsb.portal.overtime.service.LimitService;
import com.lsb.portal.overtime.service.OvertimePolicyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

// The rules HR edits at runtime, and the monthly limits. Everyone reads the rules; HR changes them.
@RestController
@RequestMapping("/api/overtime")
@Tag(name = "Overtime rules and limits")
@RequiredArgsConstructor
public class OvertimeSettingsController {

    private final OvertimePolicyService policies;
    private final CategoryService categories;
    private final LimitService limits;
    private final EmployeeLookup employees;

    @GetMapping("/policy")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public OvertimePolicyDto policy() {
        return OvertimePolicyDto.from(policies.get());
    }

    @PutMapping("/policy")
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "Change the rules: minimum length, past/future window, approval levels, default category...")
    public OvertimePolicyDto updatePolicy(@Valid @RequestBody OvertimePolicyDto request) {
        return OvertimePolicyDto.from(policies.update(request));
    }

    @GetMapping("/categories")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public List<CategoryResponse> categories(@RequestParam(defaultValue = "false") boolean all) {
        return categories.list(all).stream().map(CategoryResponse::from).toList();
    }

    @PutMapping("/categories/{code}")
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "Create or change a category: monthly limit, max hours per day type")
    public CategoryResponse saveCategory(@PathVariable String code, @Valid @RequestBody CategoryRequest request) {
        return CategoryResponse.from(categories.save(code, request));
    }

    @DeleteMapping("/categories/{code}")
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "Switch a category off (kept for history)")
    public CategoryResponse deactivateCategory(@PathVariable String code) {
        return CategoryResponse.from(categories.deactivate(code));
    }

    @GetMapping("/employees/{id}/category")
    @PreAuthorize("hasRole('HR_ADMIN')")
    public EmployeeCategoryResponse employeeCategory(@PathVariable Long id) {
        return categories.describe(id);
    }

    @PutMapping("/employees/{id}/category")
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "Put an employee in a category (null = the default category)")
    public EmployeeCategoryResponse assignCategory(@PathVariable Long id, @RequestBody CategoryAssignRequest request) {
        employees.employee(id);                                  // 404 for an unknown employee
        return categories.assign(id, request.categoryCode());
    }

    // ---------- monthly limits ----------

    @GetMapping("/limits/me")
    @PreAuthorize("hasRole('EMPLOYEE')")
    @Operation(summary = "My limit, approved, pending and remaining hours for a month (default: this month)")
    public MonthSummary myMonth(@RequestParam(required = false) Integer year, @RequestParam(required = false) Integer month) {
        return limits.summary(employees.me(), monthOrNow(year, month));
    }

    @GetMapping("/limits")
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "Every active employee's month")
    public List<MonthSummary> everyone(@RequestParam(required = false) Integer year, @RequestParam(required = false) Integer month) {
        return limits.everyone(employees.all(), monthOrNow(year, month));
    }

    @PutMapping("/limits/{employeeId}/{year}/{month}")
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "Give one employee a different limit for one month")
    public MonthSummary override(@PathVariable Long employeeId, @PathVariable int year, @PathVariable int month,
                                 @Valid @RequestBody LimitOverrideRequest request, Authentication auth) {
        YearMonth ym = LimitService.month(year, month);
        var employee = employees.employee(employeeId);
        limits.override(employeeId, ym, request.limitHours(), auth.getName());
        return limits.summary(employee, ym);
    }

    @DeleteMapping("/limits/{employeeId}/{year}/{month}")
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "Back to the category's limit")
    public MonthSummary clearOverride(@PathVariable Long employeeId, @PathVariable int year, @PathVariable int month) {
        YearMonth ym = LimitService.month(year, month);
        var employee = employees.employee(employeeId);
        limits.clearOverride(employeeId, ym);
        return limits.summary(employee, ym);
    }

    private YearMonth monthOrNow(Integer year, Integer month) {
        LocalDate today = policies.today(policies.get());
        return LimitService.month(year == null ? today.getYear() : year, month == null ? today.getMonthValue() : month);
    }
}
