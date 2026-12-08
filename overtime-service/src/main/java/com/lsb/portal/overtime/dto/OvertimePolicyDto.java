package com.lsb.portal.overtime.dto;

import com.lsb.portal.overtime.entity.OvertimePolicy;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;

// GET / PUT /api/overtime/policy
public record OvertimePolicyDto(
        @NotBlank String timeZone,
        @PositiveOrZero @Max(1440) int minMinutes,
        @PositiveOrZero @Max(366) int maxDaysInPast,
        @PositiveOrZero @Max(366) int maxDaysInFuture,
        boolean oneRequestPerDay,
        boolean weekdayMustStartAfterWorkEnd,
        @PositiveOrZero @Max(10) int approvalLevels,
        boolean requiresHrApproval,
        boolean countPendingInLimit,
        @NotBlank String defaultCategoryCode
) {
    public static OvertimePolicyDto from(OvertimePolicy p) {
        return new OvertimePolicyDto(p.getTimeZone(), p.getMinMinutes(), p.getMaxDaysInPast(), p.getMaxDaysInFuture(),
                p.isOneRequestPerDay(), p.isWeekdayMustStartAfterWorkEnd(), p.getApprovalLevels(),
                p.isRequiresHrApproval(), p.isCountPendingInLimit(), p.getDefaultCategoryCode());
    }
}
