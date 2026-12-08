package com.lsb.portal.overtime.dto;

import com.lsb.portal.overtime.entity.DayType;
import com.lsb.portal.overtime.entity.OvertimeApproval;
import com.lsb.portal.overtime.entity.OvertimeRequest;
import com.lsb.portal.overtime.entity.OvertimeStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record OvertimeResponse(Long id, Long employeeId, String employeeName, LocalDate date, LocalTime startTime,
                               LocalTime endTime, int minutes, double hours, DayType dayType, String categoryCode,
                               String reason, String justification, OvertimeStatus status, String stage,
                               List<Long> approverIds, Long currentApproverId, List<OvertimeApproval> approvals,
                               Instant decidedAt, Instant createdAt) {

    public static OvertimeResponse from(OvertimeRequest r) {
        return new OvertimeResponse(r.getId(), r.getEmployeeId(), r.getEmployeeName(), r.getDate(), r.getStartTime(),
                r.getEndTime(), r.getMinutes(), r.getMinutes() / 60.0, r.getDayType(), r.getCategoryCode(),
                r.getReason(), r.getJustification(), r.getStatus(), r.getStage(), List.copyOf(r.getApproverIds()),
                r.getCurrentApproverId(), List.copyOf(r.getApprovals()), r.getDecidedAt(), r.getCreatedAt());
    }
}
