package com.lsb.portal.payroll.dto;

// configured = false: HR didn't set this month, the policy's default applies
public record WorkingDaysDto(int year, int month, int workingDays, boolean configured) {
}
