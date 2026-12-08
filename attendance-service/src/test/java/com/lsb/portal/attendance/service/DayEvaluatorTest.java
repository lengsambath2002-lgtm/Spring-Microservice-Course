package com.lsb.portal.attendance.service;

import com.lsb.portal.attendance.dto.CheckStatus;
import com.lsb.portal.attendance.dto.DayRecord;
import com.lsb.portal.attendance.dto.DayRecord.DayType;
import com.lsb.portal.attendance.dto.DayRecord.LeavePart;
import com.lsb.portal.attendance.dto.LeaveDto;
import com.lsb.portal.attendance.dto.Totals;
import com.lsb.portal.attendance.entity.Attendance;
import com.lsb.portal.attendance.entity.AttendancePolicy;
import com.lsb.portal.attendance.entity.Scan;
import com.lsb.portal.attendance.entity.ScanType;
import com.lsb.portal.attendance.entity.WorkSchedule;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

// The cases of bizweb's LEAVE_ATTENDANCE_LOGIC_ANALYSIS.md plus the late / early / missed rules.
class DayEvaluatorTest {

    static final LocalTime START = LocalTime.of(8, 0);
    static final LocalTime END = LocalTime.of(17, 0);
    static final LocalDate TODAY = LocalDate.of(2025, 11, 20);           // a Thursday
    static final LocalTime NOW = LocalTime.of(10, 0);
    static final WorkCalendar CALENDAR = new WorkCalendar(EnumSet.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY),
            Map.of(LocalDate.of(2025, 11, 9), "Independence Day"));

    final AttendancePolicy policy = new AttendancePolicy();

    // Leave 877 of the analysis: Fri 7 Nov MORNING → Tue 11 Nov MORNING
    static final LeaveDto LEAVE_877 = new LeaveDto(877L, 2L, "ANNUAL_LEAVE",
            LocalDate.of(2025, 11, 7), "MORNING", LocalDate.of(2025, 11, 11), "MORNING", "APPROVED");

    static Attendance day(LocalDate date, Scan... scans) {
        Attendance a = new Attendance(2L, "Alice", date, new WorkSchedule("Office", "FULL_TIME", START, END, true));
        a.getScans().addAll(List.of(scans));
        return a;
    }

    static Scan in(int h, int m) {
        return new Scan(LocalTime.of(h, m), ScanType.CHECK_IN, null, null, null, null, DayEvaluator.DEVICE);
    }

    static Scan in(int h, int m, int s) {
        return new Scan(LocalTime.of(h, m, s), ScanType.CHECK_IN, null, null, null, null, DayEvaluator.DEVICE);
    }

    static Scan out(int h, int m) {
        return new Scan(LocalTime.of(h, m), ScanType.CHECK_OUT, null, null, null, null, DayEvaluator.DEVICE);
    }

    static LeaveDto fullDay(LocalDate d) {
        return new LeaveDto(1L, 2L, "SICK_LEAVE", d, "MORNING", d, "AFTERNOON", "APPROVED");
    }

    DayRecord eval(LocalDate date, List<LeaveDto> leaves, String exception, Attendance attendance) {
        return DayEvaluator.evaluate(date, TODAY, NOW, CALENDAR, LeaveDays.on(date, leaves), exception, attendance,
                START, END, policy);
    }

    @Test
    void leaveStartingInTheMorning_isAFullDay() {
        DayRecord fri = eval(LocalDate.of(2025, 11, 7), List.of(LEAVE_877), null, null);
        assertThat(fri.leave()).isEqualTo(LeavePart.FULL_DAY);
        assertThat(fri.checkInStatus()).isEqualTo(CheckStatus.ON_LEAVE);
        assertThat(fri.checkOutStatus()).isEqualTo(CheckStatus.ON_LEAVE);
        assertThat(fri.leaveType()).isEqualTo("ANNUAL_LEAVE");
    }

    @Test
    void weekendAndHolidayInsideALeave_areNotWorkdays() {
        DayRecord sat = eval(LocalDate.of(2025, 11, 8), List.of(LEAVE_877), null, null);
        DayRecord sun = eval(LocalDate.of(2025, 11, 9), List.of(LEAVE_877), null, null);
        assertThat(sat.dayType()).isEqualTo(DayType.WEEKEND);
        assertThat(sun.dayType()).isEqualTo(DayType.HOLIDAY);
        assertThat(sun.holidayName()).isEqualTo("Independence Day");
        assertThat(sat.checkInStatus()).isEqualTo(CheckStatus.NOT_REQUIRED);
        assertThat(sat.leave()).isEqualTo(LeavePart.NONE);
    }

    @Test
    void leaveEndingInTheMorning_excusesCheckInOnly_andEarlyCheckOutCounts() {
        // Tue 11 Nov: AM leave, checked out at 16:00 → early by 60 minutes (the analysis example)
        DayRecord tue = eval(LocalDate.of(2025, 11, 11), List.of(LEAVE_877), null, day(LocalDate.of(2025, 11, 11), out(16, 0)));
        assertThat(tue.leave()).isEqualTo(LeavePart.MORNING);
        assertThat(tue.checkInStatus()).isEqualTo(CheckStatus.ON_LEAVE);
        assertThat(tue.checkOutStatus()).isEqualTo(CheckStatus.EARLY);
        assertThat(tue.earlyMinutes()).isEqualTo(60);
    }

    @Test
    void afternoonLeave_excusesCheckOutOnly() {
        LeaveDto pm = new LeaveDto(1L, 2L, "ANNUAL_LEAVE", LocalDate.of(2025, 11, 12), "AFTERNOON",
                LocalDate.of(2025, 11, 12), "AFTERNOON", "APPROVED");
        DayRecord wed = eval(LocalDate.of(2025, 11, 12), List.of(pm), null, day(LocalDate.of(2025, 11, 12), in(8, 30)));
        assertThat(wed.leave()).isEqualTo(LeavePart.AFTERNOON);
        assertThat(wed.checkInStatus()).isEqualTo(CheckStatus.LATE);
        assertThat(wed.lateMinutes()).isEqualTo(30);
        assertThat(wed.checkOutStatus()).isEqualTo(CheckStatus.ON_LEAVE);
    }

    @Test
    void pendingLeave_doesNotExcuse() {
        LeaveDto pending = new LeaveDto(1L, 2L, "ANNUAL_LEAVE", LocalDate.of(2025, 11, 12), "MORNING",
                LocalDate.of(2025, 11, 12), "AFTERNOON", "PENDING");
        DayRecord wed = eval(LocalDate.of(2025, 11, 12), List.of(pending), null, null);
        assertThat(wed.checkInStatus()).isEqualTo(CheckStatus.MISSED);
    }

    @Test
    void late_usesThePolicyGraceMinutes() {
        LocalDate wed = LocalDate.of(2025, 11, 12);
        assertThat(eval(wed, List.of(), null, day(wed, in(8, 1), out(17, 0))).checkInStatus()).isEqualTo(CheckStatus.NORMAL);
        DayRecord late = eval(wed, List.of(), null, day(wed, in(8, 1, 30), out(17, 0)));
        assertThat(late.checkInStatus()).isEqualTo(CheckStatus.LATE);
        assertThat(late.lateMinutes()).isEqualTo(1);

        policy.setLateGraceMinutes(15);
        assertThat(eval(wed, List.of(), null, day(wed, in(8, 14), out(17, 0))).checkInStatus()).isEqualTo(CheckStatus.NORMAL);
    }

    @Test
    void firstCheckInAndLastCheckOutCount() {
        LocalDate wed = LocalDate.of(2025, 11, 12);
        DayRecord d = eval(wed, List.of(), null, day(wed, in(8, 40), in(7, 55), out(12, 0), out(17, 30), out(16, 0)));
        assertThat(d.checkIn()).isEqualTo(LocalTime.of(7, 55));
        assertThat(d.checkOut()).isEqualTo(LocalTime.of(17, 30));
        assertThat(d.checkInStatus()).isEqualTo(CheckStatus.NORMAL);
        assertThat(d.checkOutStatus()).isEqualTo(CheckStatus.NORMAL);
    }

    @Test
    void checkInAfterTheEndOfTheDay_isMissed() {
        LocalDate wed = LocalDate.of(2025, 11, 12);
        assertThat(eval(wed, List.of(), null, day(wed, in(17, 30))).checkInStatus()).isEqualTo(CheckStatus.MISSED);
    }

    @Test
    void checkOutBeforeTheCutOff_isMissed_andTheCutOffIsPolicy() {
        LocalDate wed = LocalDate.of(2025, 11, 12);
        assertThat(eval(wed, List.of(), null, day(wed, in(8, 0), out(12, 30))).checkOutStatus()).isEqualTo(CheckStatus.MISSED);
        policy.setCheckOutCountsFrom(LocalTime.of(12, 0));
        DayRecord d = eval(wed, List.of(), null, day(wed, in(8, 0), out(12, 30)));
        assertThat(d.checkOutStatus()).isEqualTo(CheckStatus.EARLY);
        assertThat(d.earlyMinutes()).isEqualTo(270);
    }

    @Test
    void noScans_pastDayIsMissed_todayIsInProgress_futureNotRequired() {
        LocalDate wed = LocalDate.of(2025, 11, 12);
        DayRecord past = eval(wed, List.of(), null, null);
        assertThat(past.checkInStatus()).isEqualTo(CheckStatus.MISSED);
        assertThat(past.checkOutStatus()).isEqualTo(CheckStatus.MISSED);

        DayRecord today = eval(TODAY, List.of(), null, null);
        assertThat(today.checkInStatus()).isEqualTo(CheckStatus.IN_PROGRESS);
        assertThat(today.checkOutStatus()).isEqualTo(CheckStatus.IN_PROGRESS);

        assertThat(eval(TODAY.plusDays(1), List.of(), null, null).checkInStatus()).isEqualTo(CheckStatus.NOT_REQUIRED);
    }

    @Test
    void hrException_excusesTheDay() {
        LocalDate wed = LocalDate.of(2025, 11, 12);
        DayRecord d = eval(wed, List.of(), "Business trip", null);
        assertThat(d.checkInStatus()).isEqualTo(CheckStatus.EXCUSED);
        assertThat(d.exceptionReason()).isEqualTo("Business trip");
    }

    @Test
    void hrCorrection_winsOverDeviceScans() {
        LocalDate wed = LocalDate.of(2025, 11, 12);
        Scan hrIn = new Scan(LocalTime.of(8, 0), ScanType.CHECK_IN, null, null, null, null, "HR:hana");
        DayRecord d = eval(wed, List.of(), null, day(wed, in(9, 30), out(17, 0), hrIn));
        assertThat(d.checkIn()).isEqualTo(LocalTime.of(8, 0));
        assertThat(d.checkInStatus()).isEqualTo(CheckStatus.NORMAL);
    }

    @Test
    void scheduleTimesStoredOnTheDay_winOverTodaysSchedule() {
        LocalDate wed = LocalDate.of(2025, 11, 12);
        Attendance a = day(wed, in(9, 0), out(18, 0));
        a.setStartTime(LocalTime.of(9, 0));
        a.setEndTime(LocalTime.of(18, 0));
        DayRecord d = eval(wed, List.of(), null, a);
        assertThat(d.checkInStatus()).isEqualTo(CheckStatus.NORMAL);
        assertThat(d.checkOutStatus()).isEqualTo(CheckStatus.NORMAL);
    }

    @Test
    void totals() {
        LocalDate mon = LocalDate.of(2025, 11, 10);
        List<DayRecord> days = List.of(
                eval(mon, List.of(), null, day(mon, in(8, 10), out(16, 30))),           // late 10, early 30
                eval(mon.plusDays(1), List.of(), null, null),                            // missed both
                eval(mon.plusDays(2), List.of(fullDay(mon.plusDays(2))), null, null),  // full-day leave
                eval(LocalDate.of(2025, 11, 15), List.of(), null, null));                // Saturday
        Totals t = Totals.of(days);
        assertThat(t.workdays()).isEqualTo(3);
        assertThat(t.present()).isEqualTo(1);
        assertThat(t.lateCount()).isEqualTo(1);
        assertThat(t.lateMinutes()).isEqualTo(10);
        assertThat(t.earlyMinutes()).isEqualTo(30);
        assertThat(t.missedCheckIn()).isEqualTo(1);
        assertThat(t.missedCheckOut()).isEqualTo(1);
        assertThat(t.leaveDays()).isEqualTo(1.0);
    }
}
