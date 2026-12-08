package com.lsb.portal.payroll.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

// { "year": 2027, "months": [ { "month": 1, "workingDays": 21 }, ... ] }
public record WorkingDaysBatchRequest(@Min(2000) @Max(2100) int year, @NotEmpty List<@Valid Item> months) {

    public record Item(@Min(1) @Max(12) int month, @Min(1) @Max(31) int workingDays) {
    }
}
