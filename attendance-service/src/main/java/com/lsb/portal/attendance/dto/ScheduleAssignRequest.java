package com.lsb.portal.attendance.dto;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;

// PUT /api/attendance/schedules/{id}/assign: give several employees this schedule
public record ScheduleAssignRequest(@NotEmpty List<Long> employeeIds) {
}
