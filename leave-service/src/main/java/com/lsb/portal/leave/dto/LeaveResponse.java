package com.lsb.portal.leave.dto;

import com.lsb.portal.leave.entity.LeaveRequest;
import com.lsb.portal.leave.entity.LeaveStatus;
import com.lsb.portal.leave.entity.LeaveType;

import java.time.Instant;
import java.time.LocalDate;

public record LeaveResponse(
        Long id,
        Long employeeId,
        String employeeName,
        Long managerId,
        LeaveType type,
        LocalDate startDate,
        LocalDate endDate,
        String reason,
        LeaveStatus status,
        Long approverId,
        Instant decidedAt,
        Instant createdAt
) {

    public static LeaveResponse from(LeaveRequest l) {
        return new LeaveResponse(l.getId(), l.getEmployeeId(), l.getEmployeeName(), l.getManagerId(),
                l.getType(), l.getStartDate(), l.getEndDate(), l.getReason(), l.getStatus(),
                l.getApproverId(), l.getDecidedAt(), l.getCreatedAt());
    }
}
