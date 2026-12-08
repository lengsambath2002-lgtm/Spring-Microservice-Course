package com.lsb.portal.overtime.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalTime;

// POST /api/overtime. The day type (weekday / weekend / holiday) is worked out from the date.
public record CreateOvertimeRequest(
        @NotNull LocalDate date,
        @NotNull LocalTime startTime,
        @NotNull LocalTime endTime,
        @NotBlank @Size(max = 1000) String reason,
        @Size(max = 1000) String justification       // needed for long weekday requests (see the category)
) {
}
