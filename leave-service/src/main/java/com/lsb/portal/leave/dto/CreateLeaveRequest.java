package com.lsb.portal.leave.dto;

import com.lsb.portal.leave.entity.Shift;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

// What the employee sends. Who is asking comes from the JWT, never from the body.
// type = a leave type code from GET /api/leaves/types (e.g. ANNUAL_LEAVE).
// startShift / endShift are optional: by default the leave covers whole days.
public record CreateLeaveRequest(
        @NotBlank @Size(max = 40) String type,
        @NotNull LocalDate startDate,
        Shift startShift,
        @NotNull LocalDate endDate,
        Shift endShift,
        @Size(max = 500) String reason
) {
    public CreateLeaveRequest(String type, LocalDate startDate, LocalDate endDate, String reason) {
        this(type, startDate, null, endDate, null, reason);
    }

    public Shift startShiftOrDefault() {
        return startShift == null ? Shift.MORNING : startShift;
    }

    public Shift endShiftOrDefault() {
        return endShift == null ? Shift.AFTERNOON : endShift;
    }
}
