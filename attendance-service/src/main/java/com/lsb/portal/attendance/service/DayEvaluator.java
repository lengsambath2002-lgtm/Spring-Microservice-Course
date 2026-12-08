package com.lsb.portal.attendance.service;

import com.lsb.portal.attendance.dto.CheckStatus;
import com.lsb.portal.attendance.dto.DayRecord;
import com.lsb.portal.attendance.dto.DayRecord.DayType;
import com.lsb.portal.attendance.dto.DayRecord.LeavePart;
import com.lsb.portal.attendance.entity.Attendance;
import com.lsb.portal.attendance.entity.AttendancePolicy;
import com.lsb.portal.attendance.entity.Scan;
import com.lsb.portal.attendance.entity.ScanType;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;

// The bizweb attendance rules for ONE day, as a pure function (no database, easy to test).
//
// Check-in  = earliest CHECK_IN scan (an HR correction wins over device scans)
//   morning on leave                   → ON_LEAVE
//   no scan                            → IN_PROGRESS today, else MISSED
//   after the end of the working day   → MISSED
//   after start + policy grace minutes → LATE (minutes counted from the start time)
// Check-out = latest CHECK_OUT scan (an HR correction wins)
//   afternoon on leave                 → ON_LEAVE
//   no scan, or before policy "checkOutCountsFrom" (bizweb 13:00) → IN_PROGRESS today, else MISSED
//   before the end time                → EARLY (minutes until the end time)
// Weekends, holidays and future days → NOT_REQUIRED. An HR exception → EXCUSED.
public final class DayEvaluator {

    public static final String DEVICE = "DEVICE";
    public static final String HR_PREFIX = "HR:";

    private DayEvaluator() {
    }

    public static DayRecord evaluate(LocalDate date, LocalDate today, LocalTime now, WorkCalendar calendar,
                                     LeaveDays.OnDay leave, String exceptionReason, Attendance attendance,
                                     LocalTime defaultStart, LocalTime defaultEnd, AttendancePolicy policy) {
        String holiday = calendar.holidayName(date);
        DayType dayType = holiday != null ? DayType.HOLIDAY
                : calendar.isWeekend(date) ? DayType.WEEKEND : DayType.WORKDAY;
        List<Scan> scans = attendance == null ? List.of() : List.copyOf(attendance.getScans());
        LocalTime start = attendance != null && attendance.getStartTime() != null ? attendance.getStartTime() : defaultStart;
        LocalTime end = attendance != null && attendance.getEndTime() != null ? attendance.getEndTime() : defaultEnd;
        LocalTime checkIn = pick(scans, ScanType.CHECK_IN);
        LocalTime checkOut = pick(scans, ScanType.CHECK_OUT);
        String note = attendance == null ? null : attendance.getNote();

        if (dayType != DayType.WORKDAY || date.isAfter(today)) {
            LeavePart part = dayType == DayType.WORKDAY ? leave.part() : LeavePart.NONE;
            return new DayRecord(date, dayType, holiday, part, part == LeavePart.NONE ? null : leave.type(), null,
                    start, end, checkIn, CheckStatus.NOT_REQUIRED, 0, checkOut, CheckStatus.NOT_REQUIRED, 0, note, scans);
        }
        if (exceptionReason != null) {
            return new DayRecord(date, dayType, null, leave.part(), leave.type(), exceptionReason, start, end,
                    checkIn, CheckStatus.EXCUSED, 0, checkOut, CheckStatus.EXCUSED, 0, note, scans);
        }

        boolean isToday = date.equals(today);
        LeavePart part = leave.part();

        CheckStatus in;
        long lateMinutes = 0;
        if (part == LeavePart.MORNING || part == LeavePart.FULL_DAY) {
            in = CheckStatus.ON_LEAVE;
        } else if (checkIn == null) {
            in = isToday && now.isBefore(end) ? CheckStatus.IN_PROGRESS : CheckStatus.MISSED;
        } else if (checkIn.isAfter(end)) {
            in = CheckStatus.MISSED;
        } else if (checkIn.isAfter(start.plusMinutes(policy.getLateGraceMinutes()))) {
            in = CheckStatus.LATE;
            lateMinutes = Duration.between(start, checkIn).toMinutes();
        } else {
            in = CheckStatus.NORMAL;
        }

        CheckStatus out;
        long earlyMinutes = 0;
        if (part == LeavePart.AFTERNOON || part == LeavePart.FULL_DAY) {
            out = CheckStatus.ON_LEAVE;
        } else if (checkOut == null || checkOut.isBefore(policy.getCheckOutCountsFrom())) {
            out = isToday ? CheckStatus.IN_PROGRESS : CheckStatus.MISSED;
        } else if (checkOut.isBefore(end)) {
            out = CheckStatus.EARLY;
            earlyMinutes = Duration.between(checkOut, end).toMinutes();
        } else {
            out = CheckStatus.NORMAL;
        }

        return new DayRecord(date, dayType, null, part, part == LeavePart.NONE ? null : leave.type(), null,
                start, end, checkIn, in, lateMinutes, checkOut, out, earlyMinutes, note, scans);
    }

    // HR's latest correction of that type if there is one; otherwise the first check-in / last check-out
    static LocalTime pick(List<Scan> scans, ScanType type) {
        List<Scan> ofType = scans.stream().filter(s -> s.type() == type).toList();
        List<Scan> byHr = ofType.stream().filter(s -> s.source() != null && s.source().startsWith(HR_PREFIX)).toList();
        if (!byHr.isEmpty()) {
            return byHr.getLast().time();
        }
        Comparator<Scan> byTime = Comparator.comparing(Scan::time);
        return (type == ScanType.CHECK_IN ? ofType.stream().min(byTime) : ofType.stream().max(byTime))
                .map(Scan::time).orElse(null);
    }
}
