package com.lsb.portal.payroll.service;

import com.lsb.portal.payroll.dto.OvertimeDto;
import com.lsb.portal.payroll.dto.OvertimePayResult.Line;
import com.lsb.portal.payroll.entity.PayrollPolicy;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

// The money rules of one overtime (bizweb SalaryImportService.createOvertimeRecord), every number from the policy.
// Pure: no Spring, no database, easy to test.
public final class OvertimePayCalculator {

    private OvertimePayCalculator() {
    }

    // salary / working days / hours per day, 4 decimals (bizweb rounding)
    public static BigDecimal hourlyRate(BigDecimal salary, int workingDays, PayrollPolicy p) {
        return salary.divide(BigDecimal.valueOf(workingDays), 4, RoundingMode.HALF_UP)
                .divide(p.getHoursPerDay(), 4, RoundingMode.HALF_UP);
    }

    public static Line price(OvertimeDto ot, String holidayName, BigDecimal hourlyRate, PayrollPolicy p) {
        BigDecimal total = BigDecimal.valueOf(ot.minutes()).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
        String dayType = ot.dayType() == null ? "WEEKDAY" : ot.dayType();
        boolean weekday = "WEEKDAY".equals(dayType);

        BigDecimal paid = total;
        if (weekday) {
            BigDecimal cap = ot.isJustified() ? p.getJustifiedWeekdayPaidHoursCap() : p.getWeekdayPaidHoursCap();
            paid = total.min(cap);
        }
        BigDecimal multiplier = switch (dayType) {
            case "HOLIDAY" -> p.getHolidayMultiplier();
            case "WEEKEND" -> p.getWeekendMultiplier();
            default -> p.getWeekdayMultiplier();
        };
        BigDecimal fee = paid.signum() <= 0 ? BigDecimal.ZERO.setScale(2)
                : hourlyRate.multiply(paid).multiply(multiplier).setScale(2, RoundingMode.HALF_UP);

        BigDecimal meal;
        if (weekday) {
            meal = total.compareTo(p.getWeekdayMealMinHours()) >= 0 ? p.getWeekdayMealFee() : BigDecimal.ZERO;
        } else if (total.compareTo(p.getWeekendMealMinHours()) >= 0) {
            meal = isSpecial(holidayName, p) ? p.getSpecialHolidayMealFee() : p.getWeekendMealFee();
        } else {
            meal = BigDecimal.ZERO;
        }
        meal = meal.setScale(2, RoundingMode.HALF_UP);
        return new Line(ot.id(), ot.date(), ot.startTime(), ot.endTime(), dayType, holidayName == null ? "" : holidayName,
                total, paid.setScale(2, RoundingMode.HALF_UP), multiplier, fee, meal, fee.add(meal), ot.reason());
    }

    static boolean isSpecial(String holidayName, PayrollPolicy p) {
        if (holidayName == null || holidayName.isBlank()) {
            return false;
        }
        String name = holidayName.toLowerCase(Locale.ROOT);
        return p.getSpecialHolidayKeywords().stream().anyMatch(k -> name.contains(k.toLowerCase(Locale.ROOT)));
    }

    // "$1,200.50" → 1200.50; null when it isn't a positive amount
    public static BigDecimal parseSalary(String text) {
        if (text == null) {
            return null;
        }
        String cleaned = text.trim().replace("$", "").replace(",", "").replace(" ", "");
        if (cleaned.isEmpty()) {
            return null;
        }
        try {
            BigDecimal value = new BigDecimal(cleaned);
            return value.signum() > 0 ? value : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
