package com.lsb.portal.payroll.dto;

import java.time.LocalDate;
import java.time.LocalTime;

// One overtime request from overtime-service (GET /api/overtime?status=APPROVED&from&to)
public record OvertimeDto(Long id, Long employeeId, String employeeName, LocalDate date, LocalTime startTime,
                          LocalTime endTime, int minutes, String dayType, String categoryCode, String reason,
                          String justification, String status) {

    public boolean isJustified() {
        return justification != null && !justification.isBlank();
    }
}
