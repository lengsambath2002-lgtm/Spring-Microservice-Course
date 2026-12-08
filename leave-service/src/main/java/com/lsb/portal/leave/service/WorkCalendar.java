package com.lsb.portal.leave.service;

import com.lsb.portal.leave.entity.Holiday;
import com.lsb.portal.leave.entity.Shift;
import com.lsb.portal.leave.repository.HolidayRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Set;
import java.util.stream.Collectors;

// Which days are working days, and how many working days a leave takes.
//
// A leave is a run of HALF days: from (startDate, startShift) to (endDate, endShift), both included.
// Number every half day:  index = epochDay * 2 + (AFTERNOON ? 1 : 0)
//   Mon MORNING → Mon AFTERNOON  = 2 halves = 1 day
//   Mon AFTERNOON → Tue MORNING  = 2 halves = 1 day  (½ + ½)
//   Mon MORNING → Mon MORNING    = 1 half   = 0.5 day
// Weekends (from LeavePolicy) and holidays are skipped. Two leaves overlap when their ranges share a half.
// Same results as bizweb's calculateWorkdayFraction, with simpler code.
@Component
@RequiredArgsConstructor
public class WorkCalendar {

    private final HolidayRepository holidays;
    private final LeavePolicyService policies;

    // Weekends + holidays between two dates, loaded once per calculation
    public Days between(LocalDate from, LocalDate to) {
        Set<LocalDate> holidayDates = holidays.findByDateBetweenOrderByDate(from, to).stream()
                .map(Holiday::getDate)
                .collect(Collectors.toSet());
        return new Days(Set.copyOf(policies.get().getWeekendDays()), holidayDates);
    }

    public static long halfIndex(LocalDate date, Shift shift) {
        return date.toEpochDay() * 2 + (shift == Shift.AFTERNOON ? 1 : 0);
    }

    // Do two leaves share at least one half day?
    public static boolean overlaps(LocalDate s1, Shift ss1, LocalDate e1, Shift es1,
                                   LocalDate s2, Shift ss2, LocalDate e2, Shift es2) {
        return halfIndex(s1, ss1) <= halfIndex(e2, es2) && halfIndex(s2, ss2) <= halfIndex(e1, es1);
    }

    public record Days(Set<DayOfWeek> weekendDays, Set<LocalDate> holidays) {

        public boolean isWorkingDay(LocalDate date) {
            return !weekendDays.contains(date.getDayOfWeek()) && !holidays.contains(date);
        }

        // Working days in a leave, in steps of 0.5
        public double leaveDays(LocalDate start, Shift startShift, LocalDate end, Shift endShift) {
            long first = halfIndex(start, startShift);
            long last = halfIndex(end, endShift);
            long halves = 0;
            for (long i = first; i <= last; i++) {
                if (isWorkingDay(LocalDate.ofEpochDay(Math.floorDiv(i, 2)))) {
                    halves++;
                }
            }
            return halves / 2.0;
        }

        public int workingDays(LocalDate from, LocalDate to) {
            int count = 0;
            for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
                if (isWorkingDay(d)) {
                    count++;
                }
            }
            return count;
        }
    }
}
