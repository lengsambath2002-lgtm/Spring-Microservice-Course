package com.lsb.portal.attendance.dto;

import java.time.LocalDate;

// The part of leave-service's LeaveResponse attendance needs. Shifts: MORNING / AFTERNOON.
public record LeaveDto(Long id, Long employeeId, String type, LocalDate startDate, String startShift,
                       LocalDate endDate, String endShift, String status) {

    public boolean isApproved() {
        return "APPROVED".equals(status);
    }
}
