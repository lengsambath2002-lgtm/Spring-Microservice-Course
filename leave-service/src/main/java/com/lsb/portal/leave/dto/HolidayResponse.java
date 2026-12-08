package com.lsb.portal.leave.dto;

import com.lsb.portal.leave.entity.Holiday;

import java.time.LocalDate;

public record HolidayResponse(Long id, LocalDate date, String name) {

    public static HolidayResponse from(Holiday h) {
        return new HolidayResponse(h.getId(), h.getDate(), h.getName());
    }
}
