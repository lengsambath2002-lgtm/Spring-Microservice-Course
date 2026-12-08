package com.lsb.portal.attendance.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Map;
import java.util.Set;

// Weekend days and holidays of a period, read from leave-service (HR edits them there, once for both services)
public record WorkCalendar(Set<DayOfWeek> weekendDays, Map<LocalDate, String> holidays) {

    public boolean isWeekend(LocalDate day) {
        return weekendDays.contains(day.getDayOfWeek());
    }

    public String holidayName(LocalDate day) {
        return holidays.get(day);
    }
}
