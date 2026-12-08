package com.lsb.portal.payroll.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

// Answer of the overtime-pay calculation (bizweb SalaryImportResultDto, with the reasons of skipped rows)
public record OvertimePayResult(LocalDate from, LocalDate to, int salaryYear, int salaryMonth, int workingDays,
                                String currency, List<EmployeePay> employees, List<Skipped> skipped,
                                BigDecimal totalOvertimeFee, BigDecimal totalMealFee, BigDecimal totalFee) {

    public record EmployeePay(int row, Long employeeId, String employeeName, Long departmentId, BigDecimal basicSalary,
                              BigDecimal hourlyRate, List<Line> lines, BigDecimal totalHours, BigDecimal paidHours,
                              BigDecimal overtimeFee, BigDecimal mealFee, BigDecimal totalFee) {
    }

    public record Line(Long overtimeId, LocalDate date, LocalTime startTime, LocalTime endTime, String dayType,
                       String holiday, BigDecimal totalHours, BigDecimal paidHours, BigDecimal multiplier,
                       BigDecimal overtimeFee, BigDecimal mealFee, BigDecimal totalFee, String reason) {
    }

    // A salary row that produced nothing, and why (bizweb only logged it)
    public record Skipped(int row, String employee, String reason) {
    }
}
