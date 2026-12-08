package com.lsb.portal.payroll.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record WorkingDaysRequest(@Min(1) @Max(31) int workingDays) {
}
