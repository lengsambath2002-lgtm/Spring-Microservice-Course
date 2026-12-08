package com.lsb.portal.payroll.service;

import com.lsb.portal.payroll.dto.PayrollPolicyDto;
import com.lsb.portal.payroll.entity.PayrollPolicy;
import com.lsb.portal.payroll.exception.BadRequestException;
import com.lsb.portal.payroll.repository.PayrollPolicyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class PayrollPolicyService {

    private final PayrollPolicyRepository repository;

    @Transactional(readOnly = true)
    public PayrollPolicy get() {
        return repository.findById(PayrollPolicy.ID).orElseGet(PayrollPolicy::new);
    }

    @Transactional
    public PayrollPolicy update(PayrollPolicyDto dto) {
        if (dto.justifiedWeekdayPaidHoursCap().compareTo(dto.weekdayPaidHoursCap()) < 0) {
            throw new BadRequestException("justifiedWeekdayPaidHoursCap can't be below weekdayPaidHoursCap");
        }
        PayrollPolicy p = repository.findById(PayrollPolicy.ID).orElseGet(PayrollPolicy::new);
        p.setCurrency(dto.currency());
        p.setDefaultWorkingDays(dto.defaultWorkingDays());
        if (dto.maxPeriodDays() != null) {
            p.setMaxPeriodDays(dto.maxPeriodDays());
        }
        p.setHoursPerDay(dto.hoursPerDay());
        p.setWeekdayMultiplier(dto.weekdayMultiplier());
        p.setWeekendMultiplier(dto.weekendMultiplier());
        p.setHolidayMultiplier(dto.holidayMultiplier());
        p.setWeekdayPaidHoursCap(dto.weekdayPaidHoursCap());
        p.setJustifiedWeekdayPaidHoursCap(dto.justifiedWeekdayPaidHoursCap());
        p.setWeekdayMealFee(dto.weekdayMealFee());
        p.setWeekdayMealMinHours(dto.weekdayMealMinHours());
        p.setWeekendMealFee(dto.weekendMealFee());
        p.setWeekendMealMinHours(dto.weekendMealMinHours());
        p.setSpecialHolidayMealFee(dto.specialHolidayMealFee());
        p.setSpecialHolidayKeywords(new ArrayList<>(dto.specialHolidayKeywords() == null ? java.util.List.of()
                : dto.specialHolidayKeywords().stream()
                        .filter(k -> k != null && !k.isBlank())
                        .map(k -> k.trim().toLowerCase(Locale.ROOT))
                        .distinct()
                        .toList()));
        return repository.save(p);
    }
}
