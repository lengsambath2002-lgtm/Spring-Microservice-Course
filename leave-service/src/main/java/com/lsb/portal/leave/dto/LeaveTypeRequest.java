package com.lsb.portal.leave.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

// PUT /api/leaves/types/{code}: create or change a leave type (HR_ADMIN).
public record LeaveTypeRequest(
        @NotBlank @Size(max = 100) String name,
        @Size(max = 300) String description,
        @PositiveOrZero double defaultDays,
        @Positive Double minDaysPerRequest,
        @Positive Double maxDaysPerRequest,
        @Min(0) @Max(5) int approvalLevels,
        boolean requiresHrApproval,
        boolean deductsBalance,
        boolean annualLeaveRules,
        Boolean active
) {
}
