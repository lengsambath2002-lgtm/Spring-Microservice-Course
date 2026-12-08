package com.lsb.portal.payroll.dto;

import com.lsb.portal.payroll.entity.PayrollPolicy;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;
import java.util.List;

public record PayrollPolicyDto(
        @NotBlank @Pattern(regexp = "[A-Z]{3}") String currency,
        @Min(1) @Max(31) int defaultWorkingDays,
        @Min(1) @Max(366) Integer maxPeriodDays,       // null = keep the current value
        @NotNull @DecimalMin(value = "0.5") BigDecimal hoursPerDay,
        @NotNull @DecimalMin("0") BigDecimal weekdayMultiplier,
        @NotNull @DecimalMin("0") BigDecimal weekendMultiplier,
        @NotNull @DecimalMin("0") BigDecimal holidayMultiplier,
        @NotNull @DecimalMin("0") BigDecimal weekdayPaidHoursCap,
        @NotNull @DecimalMin("0") BigDecimal justifiedWeekdayPaidHoursCap,
        @NotNull @DecimalMin("0") BigDecimal weekdayMealFee,
        @NotNull @DecimalMin("0") BigDecimal weekdayMealMinHours,
        @NotNull @DecimalMin("0") BigDecimal weekendMealFee,
        @NotNull @DecimalMin("0") BigDecimal weekendMealMinHours,
        @NotNull @DecimalMin("0") BigDecimal specialHolidayMealFee,
        List<String> specialHolidayKeywords
) {
    public static PayrollPolicyDto from(PayrollPolicy p) {
        return new PayrollPolicyDto(p.getCurrency(), p.getDefaultWorkingDays(), p.getMaxPeriodDays(), p.getHoursPerDay(),
                p.getWeekdayMultiplier(), p.getWeekendMultiplier(), p.getHolidayMultiplier(), p.getWeekdayPaidHoursCap(),
                p.getJustifiedWeekdayPaidHoursCap(), p.getWeekdayMealFee(), p.getWeekdayMealMinHours(),
                p.getWeekendMealFee(), p.getWeekendMealMinHours(), p.getSpecialHolidayMealFee(),
                List.copyOf(p.getSpecialHolidayKeywords()));
    }
}
