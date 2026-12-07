package com.lsb.portal.leave.dto;

import com.lsb.portal.leave.entity.LeaveType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

// What the employee sends. Who is asking comes from the JWT, never from the body.
public record CreateLeaveRequest(
        @NotNull LeaveType type,
        @NotNull LocalDate startDate,
        @NotNull LocalDate endDate,
        @Size(max = 500) String reason
) {
}
