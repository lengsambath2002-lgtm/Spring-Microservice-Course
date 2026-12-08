package com.lsb.portal.overtime.dto;

import com.lsb.portal.overtime.entity.OvertimeCategory;

public record CategoryResponse(String code, String name, double monthlyLimitHours, double maxWeekdayHours,
                               Double justificationAfterWeekdayHours, double maxWeekendHours, double maxHolidayHours,
                               boolean active) {

    public static CategoryResponse from(OvertimeCategory c) {
        return new CategoryResponse(c.getCode(), c.getName(), c.getMonthlyLimitHours(), c.getMaxWeekdayHours(),
                c.getJustificationAfterWeekdayHours(), c.getMaxWeekendHours(), c.getMaxHolidayHours(), c.isActive());
    }
}
