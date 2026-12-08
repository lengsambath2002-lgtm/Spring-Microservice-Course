package com.lsb.portal.payroll.dto;

import jakarta.validation.constraints.NotBlank;

// One employee's monthly salary as HR gives it. employee = id ("3") or e-mail; salary e.g. "$1,200.50"
public record SalaryLine(@NotBlank String employee, @NotBlank String salary) {
}
