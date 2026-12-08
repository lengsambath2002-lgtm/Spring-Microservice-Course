package com.lsb.portal.overtime.service;

import com.lsb.portal.overtime.client.LeaveClient;
import com.lsb.portal.overtime.dto.HolidayDto;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

// Weekends + holidays of a year from leave-service. Down → 503: a wrong day type would apply the wrong limits.
@Service
@RequiredArgsConstructor
public class CalendarLookup {

    private static final String LEAVE_SERVICE = "leave-service";

    private final LeaveClient client;

    @Retry(name = LEAVE_SERVICE, fallbackMethod = "calendarFallback")
    @CircuitBreaker(name = LEAVE_SERVICE)
    public WorkCalendar calendar(int year) {
        Set<DayOfWeek> weekend = client.policy().weekendDays();
        Map<LocalDate, String> holidays = new HashMap<>();
        for (HolidayDto h : client.holidays(year)) {
            holidays.put(h.date(), h.name());
        }
        return new WorkCalendar(weekend == null || weekend.isEmpty() ? EnumSet.noneOf(DayOfWeek.class) : Set.copyOf(weekend),
                Map.copyOf(holidays));
    }

    private WorkCalendar calendarFallback(int year, Throwable ex) {
        throw RemoteFailures.unavailable(LEAVE_SERVICE, ex);
    }
}
