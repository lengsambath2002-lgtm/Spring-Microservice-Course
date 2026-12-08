package com.lsb.portal.overtime.dto;

import com.lsb.portal.overtime.entity.OvertimeHistory;
import com.lsb.portal.overtime.entity.OvertimeStatus;

import java.time.Instant;

public record HistoryResponse(String action, OvertimeStatus fromStatus, OvertimeStatus toStatus, String actor,
                              String note, Instant at) {

    public static HistoryResponse from(OvertimeHistory h) {
        return new HistoryResponse(h.getAction(), h.getFromStatus(), h.getToStatus(), h.getActor(), h.getNote(), h.getAt());
    }
}
