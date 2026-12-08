package com.lsb.portal.overtime.dto;

import java.time.LocalTime;

// The part of attendance-service's employee settings overtime needs: the work schedule in force
public record AttendanceSettingDto(Schedule effectiveSchedule) {

    public record Schedule(Long id, String name, LocalTime startTime, LocalTime endTime) {
    }
}
