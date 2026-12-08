package com.lsb.portal.leave.dto;

import com.lsb.portal.leave.entity.LeaveApproval;
import com.lsb.portal.leave.entity.LeaveRequest;
import com.lsb.portal.leave.entity.LeaveStatus;
import com.lsb.portal.leave.entity.Shift;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

// stage tells where a PENDING request is: WAITING_MANAGER_LEVEL_1, WAITING_MANAGER_LEVEL_2, WAITING_HR...
public record LeaveResponse(
        Long id,
        Long employeeId,
        String employeeName,
        Long managerId,
        String type,
        LocalDate startDate,
        Shift startShift,
        LocalDate endDate,
        Shift endShift,
        Double days,
        String reason,
        LeaveStatus status,
        String stage,
        List<Long> approverIds,
        Long currentApproverId,
        List<LeaveApproval> approvals,
        Long approverId,
        Instant decidedAt,
        Instant createdAt
) {

    public static LeaveResponse from(LeaveRequest l) {
        return new LeaveResponse(l.getId(), l.getEmployeeId(), l.getEmployeeName(), l.getManagerId(),
                l.getLeaveTypeCode(), l.getStartDate(), l.getStartShift(), l.getEndDate(), l.getEndShift(),
                l.getDays(), l.getReason(), l.getStatus(), l.getStage(), List.copyOf(l.getApproverIds()),
                l.getCurrentApproverId(), List.copyOf(l.getApprovals()), l.getApproverId(), l.getDecidedAt(),
                l.getCreatedAt());
    }
}
