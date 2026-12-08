package com.lsb.portal.attendance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalTime;

public record WorkScheduleRequest(
        @NotBlank @Size(max = 100) String name,
        @NotNull @Pattern(regexp = "FULL_TIME|PART_TIME", message = "must be FULL_TIME or PART_TIME") String workType,
        @NotNull LocalTime startTime,
        @NotNull LocalTime endTime,
        Boolean defaultForWorkType,
        Boolean active
) {
}
