package com.lsb.portal.attendance.dto;

// One line of HR's company report
public record EmployeeTotals(Long employeeId, String employeeName, Totals totals) {
}
