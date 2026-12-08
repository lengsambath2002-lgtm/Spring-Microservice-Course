package com.lsb.portal.attendance.dto;

import java.time.DayOfWeek;
import java.util.Set;

// From GET /api/leaves/policy: attendance uses the same weekend days as leave (one place for HR to edit)
public record LeaveCalendarPolicyDto(Set<DayOfWeek> weekendDays) {
}
