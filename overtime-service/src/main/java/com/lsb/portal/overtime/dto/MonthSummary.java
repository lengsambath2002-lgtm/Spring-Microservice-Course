package com.lsb.portal.overtime.dto;

// One employee's overtime in one month (bizweb OvertimeBalanceResponseDto)
public record MonthSummary(Long employeeId, String employeeName, int year, int month, String categoryCode,
                           double limitHours, double approvedHours, double pendingHours, double remainingHours,
                           boolean overridden) {
}
