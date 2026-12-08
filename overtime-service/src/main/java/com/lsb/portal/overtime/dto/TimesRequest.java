package com.lsb.portal.overtime.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalTime;

// PUT /api/overtime/{id}/times: HR changes the hours of a request (bizweb updateOverTimeInfo)
public record TimesRequest(@NotNull LocalTime startTime, @NotNull LocalTime endTime,
                           @NotBlank @Size(max = 1000) String note) {
}
