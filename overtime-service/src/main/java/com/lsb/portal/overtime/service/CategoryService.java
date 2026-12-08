package com.lsb.portal.overtime.service;

import com.lsb.portal.overtime.dto.CategoryRequest;
import com.lsb.portal.overtime.dto.CategoryResponse;
import com.lsb.portal.overtime.dto.EmployeeCategoryResponse;
import com.lsb.portal.overtime.entity.EmployeeOvertimeSetting;
import com.lsb.portal.overtime.entity.OvertimeCategory;
import com.lsb.portal.overtime.entity.OvertimePolicy;
import com.lsb.portal.overtime.exception.BadRequestException;
import com.lsb.portal.overtime.exception.ConflictException;
import com.lsb.portal.overtime.exception.NotFoundException;
import com.lsb.portal.overtime.repository.EmployeeOvertimeSettingRepository;
import com.lsb.portal.overtime.repository.OvertimeCategoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.regex.Pattern;

// Overtime categories (bizweb JobType SW / NON_SW, now any number of them) and who is in which
@Service
@RequiredArgsConstructor
public class CategoryService {

    private static final Pattern CODE = Pattern.compile("[A-Z][A-Z0-9_]{1,39}");

    private final OvertimeCategoryRepository categories;
    private final EmployeeOvertimeSettingRepository settings;
    private final OvertimePolicyService policies;

    @Transactional(readOnly = true)
    public List<OvertimeCategory> list(boolean includeInactive) {
        return includeInactive ? categories.findAllByOrderByCode() : categories.findByActiveTrueOrderByCode();
    }

    @Transactional(readOnly = true)
    public OvertimeCategory get(String code) {
        return categories.findById(code.toUpperCase())
                .orElseThrow(() -> new NotFoundException("Overtime category " + code + " not found"));
    }

    @Transactional
    public OvertimeCategory save(String rawCode, CategoryRequest r) {
        String code = rawCode.trim().toUpperCase();
        if (!CODE.matcher(code).matches()) {
            throw new BadRequestException("Category code must be 2-40 letters, digits or _ and start with a letter");
        }
        if (r.justificationAfterWeekdayHours() != null && r.justificationAfterWeekdayHours() >= r.maxWeekdayHours()) {
            throw new BadRequestException("justificationAfterWeekdayHours must be below maxWeekdayHours (or null)");
        }
        boolean active = r.active() == null || r.active();
        if (!active && code.equals(policies.get().getDefaultCategoryCode())) {
            throw new ConflictException(code + " is the default category: choose another default first");
        }
        OvertimeCategory c = categories.findById(code).orElseGet(OvertimeCategory::new);
        c.setCode(code);
        c.setName(r.name().trim());
        c.setMonthlyLimitHours(r.monthlyLimitHours());
        c.setMaxWeekdayHours(r.maxWeekdayHours());
        c.setJustificationAfterWeekdayHours(r.justificationAfterWeekdayHours());
        c.setMaxWeekendHours(r.maxWeekendHours());
        c.setMaxHolidayHours(r.maxHolidayHours());
        c.setActive(active);
        return categories.save(c);
    }

    // Categories are kept for history: "delete" switches one off
    @Transactional
    public OvertimeCategory deactivate(String code) {
        OvertimeCategory c = get(code);
        if (c.getCode().equals(policies.get().getDefaultCategoryCode())) {
            throw new ConflictException(c.getCode() + " is the default category: choose another default first");
        }
        c.setActive(false);
        return c;
    }

    // HR's choice if it is still active, else the policy's default
    @Transactional(readOnly = true)
    public OvertimeCategory categoryFor(Long employeeId) {
        OvertimePolicy policy = policies.get();
        return settings.findById(employeeId)
                .flatMap(s -> categories.findById(s.getCategoryCode()))
                .filter(OvertimeCategory::isActive)
                .or(() -> categories.findById(policy.getDefaultCategoryCode()))
                .orElseThrow(() -> new BadRequestException("No overtime category configured: HR must create one"));
    }

    @Transactional
    public EmployeeCategoryResponse assign(Long employeeId, String code) {
        if (code == null || code.isBlank()) {
            settings.deleteById(employeeId);
        } else {
            OvertimeCategory c = get(code);
            if (!c.isActive()) {
                throw new BadRequestException("Category " + c.getCode() + " is not active");
            }
            settings.save(new EmployeeOvertimeSetting(employeeId, c.getCode()));
        }
        return describe(employeeId);
    }

    @Transactional(readOnly = true)
    public EmployeeCategoryResponse describe(Long employeeId) {
        String assigned = settings.findById(employeeId).map(EmployeeOvertimeSetting::getCategoryCode).orElse(null);
        return new EmployeeCategoryResponse(employeeId, assigned, CategoryResponse.from(categoryFor(employeeId)));
    }
}
