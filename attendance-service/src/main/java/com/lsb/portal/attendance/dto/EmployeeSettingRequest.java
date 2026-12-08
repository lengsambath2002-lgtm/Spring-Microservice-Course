package com.lsb.portal.attendance.dto;

// PUT /api/attendance/employees/{id}/settings. null scheduleId / allowMultipleDevices = use the default.
public record EmployeeSettingRequest(Long scheduleId, Boolean allowMultipleDevices, Boolean exemptFromLocation) {
}
