package com.lsb.portal.attendance.dto;

import com.lsb.portal.attendance.entity.WorkSchedule;
import com.lsb.portal.attendance.service.WorkScheduleService;

import java.time.LocalTime;

public record WorkScheduleResponse(Long id, String name, String workType, LocalTime startTime, LocalTime endTime,
                                   double hours, boolean defaultForWorkType, boolean active) {

    public static WorkScheduleResponse from(WorkSchedule s) {
        return new WorkScheduleResponse(s.getId(), s.getName(), s.getWorkType(), s.getStartTime(), s.getEndTime(),
                WorkScheduleService.hours(s.getStartTime(), s.getEndTime()), s.isDefaultForWorkType(), s.isActive());
    }
}
