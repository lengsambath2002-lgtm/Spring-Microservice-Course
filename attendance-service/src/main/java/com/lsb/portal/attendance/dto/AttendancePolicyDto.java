package com.lsb.portal.attendance.dto;

import com.lsb.portal.attendance.entity.AttendancePolicy;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Min;

import java.time.LocalTime;

// GET / PUT /api/attendance/policy. scanKeySet is read-only (change the key with PUT /policy/scan-key).
public record AttendancePolicyDto(
        @NotBlank String timeZone,
        @PositiveOrZero @Max(240) int lateGraceMinutes,
        @NotNull LocalTime checkOutCountsFrom,
        @PositiveOrZero @Max(24) double minFullTimeHours,
        @PositiveOrZero @Max(24) double minPartTimeHours,
        boolean requireRegisteredDevice,
        boolean autoApproveFirstDevice,
        boolean allowMultipleDevices,
        boolean requireLocation,
        @PositiveOrZero double iosExtraMeters,
        @PositiveOrZero double otherExtraMeters,
        @Min(1) @Max(3660) Integer maxReportDays,      // null = keep the current value
        Boolean scanKeySet
) {
    public static AttendancePolicyDto from(AttendancePolicy p) {
        return new AttendancePolicyDto(p.getTimeZone(), p.getLateGraceMinutes(), p.getCheckOutCountsFrom(),
                p.getMinFullTimeHours(), p.getMinPartTimeHours(), p.isRequireRegisteredDevice(),
                p.isAutoApproveFirstDevice(), p.isAllowMultipleDevices(), p.isRequireLocation(),
                p.getIosExtraMeters(), p.getOtherExtraMeters(), p.maxReportDays(), p.getScanKeyHash() != null);
    }
}
