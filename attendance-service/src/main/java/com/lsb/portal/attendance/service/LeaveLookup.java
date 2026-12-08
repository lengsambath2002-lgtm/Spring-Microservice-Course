package com.lsb.portal.attendance.service;

import com.lsb.portal.attendance.client.LeaveClient;
import com.lsb.portal.attendance.dto.HolidayDto;
import com.lsb.portal.attendance.dto.LeaveDto;
import com.lsb.portal.attendance.exception.ServiceUnavailableException;
import feign.FeignException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Calls to leave-service: weekends + holidays (calendar) and approved leaves.
// No silent fallback: without them a holiday or a leave day would wrongly show as "missed" → 503 instead.
@Slf4j
@Service
@RequiredArgsConstructor
public class LeaveLookup {

    private static final String LEAVE_SERVICE = "leave-service";

    private final LeaveClient client;

    @Retry(name = LEAVE_SERVICE, fallbackMethod = "calendarFallback")
    @CircuitBreaker(name = LEAVE_SERVICE)
    public WorkCalendar calendar(LocalDate from, LocalDate to) {
        Set<DayOfWeek> weekend = client.policy().weekendDays();
        Map<LocalDate, String> holidays = new HashMap<>();
        for (int year = from.getYear(); year <= to.getYear(); year++) {
            for (HolidayDto h : client.holidays(year)) {
                holidays.put(h.date(), h.name());
            }
        }
        return new WorkCalendar(weekend == null || weekend.isEmpty() ? EnumSet.noneOf(DayOfWeek.class) : Set.copyOf(weekend),
                Map.copyOf(holidays));
    }

    // The caller's own approved leaves
    @Retry(name = LEAVE_SERVICE, fallbackMethod = "leavesFallback")
    @CircuitBreaker(name = LEAVE_SERVICE)
    public List<LeaveDto> myApprovedLeaves() {
        return client.myLeaves().stream().filter(LeaveDto::isApproved).toList();
    }

    // Everyone's approved leaves touching [from, to] (the caller must be HR)
    @Retry(name = LEAVE_SERVICE, fallbackMethod = "rangeFallback")
    @CircuitBreaker(name = LEAVE_SERVICE)
    public List<LeaveDto> approvedLeaves(LocalDate from, LocalDate to) {
        return client.search("APPROVED", from.toString(), to.toString());
    }

    private WorkCalendar calendarFallback(LocalDate from, LocalDate to, Throwable ex) {
        throw unavailable(ex);
    }

    private List<LeaveDto> leavesFallback(Throwable ex) {
        throw unavailable(ex);
    }

    private List<LeaveDto> rangeFallback(LocalDate from, LocalDate to, Throwable ex) {
        throw unavailable(ex);
    }

    private static RuntimeException unavailable(Throwable ex) {
        if (ex instanceof FeignException.Unauthorized || ex instanceof FeignException.Forbidden) {
            return (FeignException) ex;
        }
        log.warn("leave-service unavailable: {}", ex.toString());
        return new ServiceUnavailableException("leave-service is unavailable (holidays and leaves), try again later");
    }
}
