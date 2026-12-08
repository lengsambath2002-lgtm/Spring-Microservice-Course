package com.lsb.portal.overtime.service;

import com.lsb.portal.overtime.entity.DayType;
import com.lsb.portal.overtime.entity.OvertimeCategory;
import com.lsb.portal.overtime.entity.OvertimePolicy;
import com.lsb.portal.overtime.exception.BadRequestException;

import java.time.LocalDate;

// bizweb's overtime checks as pure functions, every number read from the policy or the category.
public final class OvertimeRules {

    private OvertimeRules() {
    }

    public static DayType dayType(LocalDate date, WorkCalendar calendar) {
        if (calendar.holidayName(date) != null) return DayType.HOLIDAY;
        if (calendar.isWeekend(date)) return DayType.WEEKEND;
        return DayType.WEEKDAY;
    }

    // Length checks. justificationNeeded = false for HR, who may change hours without one.
    public static void checkLength(int minutes, DayType dayType, OvertimeCategory category, OvertimePolicy policy,
                                   String justification, boolean justificationNeeded) {
        if (minutes < policy.getMinMinutes()) {
            throw new BadRequestException("Overtime must be at least " + policy.getMinMinutes() + " minutes");
        }
        double max = category.maxHours(dayType);
        if (minutes > max * 60) {
            throw new BadRequestException(String.format("%s overtime can be at most %s hours for category %s",
                    dayType, hours(max), category.getCode()));
        }
        Double after = category.getJustificationAfterWeekdayHours();
        if (justificationNeeded && dayType == DayType.WEEKDAY && after != null && minutes > after * 60
                && (justification == null || justification.isBlank())) {
            throw new BadRequestException(String.format(
                    "Weekday overtime over %s hours needs a justification", hours(after)));
        }
    }

    public static String hours(double h) {
        return h == Math.rint(h) ? String.valueOf((long) h) : String.valueOf(h);
    }
}
