package com.lsb.portal.attendance.dto;

// The settings HR stored for one employee, and what they mean right now (effective*)
public record EmployeeSettingResponse(Long employeeId, Long scheduleId, Boolean allowMultipleDevices,
                                      boolean exemptFromLocation, WorkScheduleResponse effectiveSchedule,
                                      boolean effectiveMultipleDevices) {
}
