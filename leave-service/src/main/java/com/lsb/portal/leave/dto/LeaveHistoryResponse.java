package com.lsb.portal.leave.dto;

import com.lsb.portal.leave.entity.LeaveHistory;
import com.lsb.portal.leave.entity.LeaveStatus;

import java.time.Instant;

public record LeaveHistoryResponse(LeaveStatus fromStatus, LeaveStatus toStatus, String action,
                                   String actor, String note, Instant at) {

    public static LeaveHistoryResponse from(LeaveHistory h) {
        return new LeaveHistoryResponse(h.getFromStatus(), h.getToStatus(), h.getAction(), h.getActor(),
                h.getNote(), h.getAt());
    }
}
