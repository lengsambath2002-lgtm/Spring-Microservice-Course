package com.lsb.portal.overtime.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

// PUT /api/overtime/categories/{code}: create or change a category
public record CategoryRequest(
        @NotBlank @Size(max = 100) String name,
        @NotNull @PositiveOrZero @Max(744) Double monthlyLimitHours,
        @NotNull @PositiveOrZero @Max(24) Double maxWeekdayHours,
        @Positive @Max(24) Double justificationAfterWeekdayHours,     // null = never needed
        @NotNull @PositiveOrZero @Max(24) Double maxWeekendHours,
        @NotNull @PositiveOrZero @Max(24) Double maxHolidayHours,
        Boolean active
) {
}
