package com.lsb.portal.overtime.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record LimitOverrideRequest(@NotNull @PositiveOrZero @Max(744) Double limitHours) {
}
