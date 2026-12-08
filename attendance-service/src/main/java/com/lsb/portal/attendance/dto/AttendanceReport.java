package com.lsb.portal.attendance.dto;

import java.time.LocalDate;
import java.util.List;

public record AttendanceReport(Long employeeId, String employeeName, LocalDate from, LocalDate to,
                               Totals totals, List<DayRecord> days) {
}
