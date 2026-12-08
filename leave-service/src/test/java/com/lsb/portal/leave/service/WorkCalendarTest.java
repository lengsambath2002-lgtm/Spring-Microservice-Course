package com.lsb.portal.leave.service;

import com.lsb.portal.leave.entity.Shift;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Set;

import static com.lsb.portal.leave.entity.Shift.AFTERNOON;
import static com.lsb.portal.leave.entity.Shift.MORNING;
import static org.assertj.core.api.Assertions.assertThat;

// The day counting from bizweb's LEAVE_ATTENDANCE_LOGIC_ANALYSIS.md (Fri 7 → Tue 11 Nov 2025, Sun 9 a holiday).
class WorkCalendarTest {

    static final LocalDate FRI_7 = LocalDate.of(2025, 11, 7);
    static final LocalDate MON_10 = LocalDate.of(2025, 11, 10);
    static final LocalDate TUE_11 = LocalDate.of(2025, 11, 11);
    static final LocalDate WED_12 = LocalDate.of(2025, 11, 12);

    final WorkCalendar.Days days = new WorkCalendar.Days(
            EnumSet.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY), Set.of(LocalDate.of(2025, 11, 9)));

    @Test
    void singleDay() {
        assertThat(days.leaveDays(WED_12, MORNING, WED_12, AFTERNOON)).isEqualTo(1.0);   // full day
        assertThat(days.leaveDays(WED_12, MORNING, WED_12, MORNING)).isEqualTo(0.5);     // AM only
        assertThat(days.leaveDays(WED_12, AFTERNOON, WED_12, AFTERNOON)).isEqualTo(0.5); // PM only
    }

    @Test
    void multiDay_skipsTheWeekend() {
        // leave 877: Fri full, Sat/Sun off, Mon full, Tue morning only = 2.5
        assertThat(days.leaveDays(FRI_7, MORNING, TUE_11, MORNING)).isEqualTo(2.5);
        // starting in the afternoon: Fri ½ + Mon 1 + Tue 1 = 2.5
        assertThat(days.leaveDays(FRI_7, AFTERNOON, TUE_11, AFTERNOON)).isEqualTo(2.5);
    }

    @Test
    void holidaysAreNotCounted() {
        WorkCalendar.Days withHoliday = new WorkCalendar.Days(EnumSet.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY),
                Set.of(MON_10));
        assertThat(withHoliday.leaveDays(FRI_7, MORNING, TUE_11, AFTERNOON)).isEqualTo(2.0);
        assertThat(withHoliday.isWorkingDay(MON_10)).isFalse();
    }

    @Test
    void weekendDaysComeFromThePolicy() {
        WorkCalendar.Days sixDayWeek = new WorkCalendar.Days(EnumSet.of(DayOfWeek.SUNDAY), Set.of());
        assertThat(sixDayWeek.leaveDays(FRI_7, MORNING, MON_10, AFTERNOON)).isEqualTo(3.0);   // Fri, Sat, Mon
    }

    @Test
    void overlapsWorkOnHalfDays() {
        assertThat(WorkCalendar.overlaps(WED_12, MORNING, WED_12, MORNING, WED_12, AFTERNOON, WED_12, AFTERNOON))
                .isFalse();                                                           // AM vs PM
        assertThat(WorkCalendar.overlaps(FRI_7, MORNING, TUE_11, MORNING, TUE_11, MORNING, WED_12, AFTERNOON))
                .isTrue();                                                            // share Tue AM
        assertThat(WorkCalendar.overlaps(FRI_7, MORNING, TUE_11, MORNING, TUE_11, AFTERNOON, WED_12, AFTERNOON))
                .isFalse();                                                           // Tue AM vs Tue PM
    }

    @Test
    void halfIndexOrdersHalfDays() {
        assertThat(WorkCalendar.halfIndex(WED_12, Shift.MORNING)).isLessThan(WorkCalendar.halfIndex(WED_12, Shift.AFTERNOON));
        assertThat(WorkCalendar.halfIndex(TUE_11, Shift.AFTERNOON)).isLessThan(WorkCalendar.halfIndex(WED_12, Shift.MORNING));
    }
}
