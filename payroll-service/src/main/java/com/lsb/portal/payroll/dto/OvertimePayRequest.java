package com.lsb.portal.payroll.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.List;

// The overtime of [from, to] (e.g. 16 Oct → 15 Nov) priced with the working days of the salary month
// (default: the month of `to`). Salaries are used for this calculation only and never stored.
public record OvertimePayRequest(@NotNull LocalDate from, @NotNull LocalDate to,
                                 @Min(2000) @Max(2100) Integer salaryYear, @Min(1) @Max(12) Integer salaryMonth,
                                 @NotEmpty List<@Valid SalaryLine> salaries) {
}
