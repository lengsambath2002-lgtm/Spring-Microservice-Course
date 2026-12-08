package com.lsb.portal.attendance.dto;

import com.lsb.portal.attendance.entity.AttendanceException;

import java.time.LocalDate;

public record ExceptionResponse(Long id, Long employeeId, LocalDate startDate, LocalDate endDate, String reason,
                                String createdBy) {

    public static ExceptionResponse from(AttendanceException e) {
        return new ExceptionResponse(e.getId(), e.getEmployeeId(), e.getStartDate(), e.getEndDate(), e.getReason(),
                e.getCreatedBy());
    }
}
