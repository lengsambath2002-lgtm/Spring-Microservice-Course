package com.lsb.portal.attendance.service;

import com.lsb.portal.attendance.dto.DayRecord.LeavePart;
import com.lsb.portal.attendance.dto.LeaveDto;

import java.time.LocalDate;
import java.util.List;

// Which half of a day an employee's APPROVED leave covers (bizweb IS_AM_LEAVE / IS_PM_LEAVE).
// A leave runs from (startDate, startShift) to (endDate, endShift), both halves included. Number every half day
//   index = epochDay * 2 + (AFTERNOON ? 1 : 0)
// and the morning / afternoon of a day is on leave when its index is inside the leave's range.
// e.g. Fri MORNING -> Tue MORNING: Fri, Mon full days; Tue morning only (check-in excused, check-out required).
public final class LeaveDays {

    public record OnDay(LeavePart part, String type) {
        static final OnDay NONE = new OnDay(LeavePart.NONE, null);
    }

    private LeaveDays() {
    }

    public static long halfIndex(LocalDate date, String shift) {
        return date.toEpochDay() * 2 + ("AFTERNOON".equals(shift) ? 1 : 0);
    }

    public static OnDay on(LocalDate day, List<LeaveDto> leaves) {
        boolean morning = false;
        boolean afternoon = false;
        String type = null;
        long am = halfIndex(day, "MORNING");
        long pm = halfIndex(day, "AFTERNOON");
        for (LeaveDto leave : leaves) {
            if (!leave.isApproved() || leave.startDate() == null || leave.endDate() == null) {
                continue;
            }
            long from = halfIndex(leave.startDate(), leave.startShift() == null ? "MORNING" : leave.startShift());
            long to = halfIndex(leave.endDate(), leave.endShift() == null ? "AFTERNOON" : leave.endShift());
            boolean coversAm = from <= am && am <= to;
            boolean coversPm = from <= pm && pm <= to;
            if (coversAm || coversPm) {
                type = type == null ? leave.type() : type;
            }
            morning |= coversAm;
            afternoon |= coversPm;
        }
        if (morning && afternoon) return new OnDay(LeavePart.FULL_DAY, type);
        if (morning) return new OnDay(LeavePart.MORNING, type);
        if (afternoon) return new OnDay(LeavePart.AFTERNOON, type);
        return OnDay.NONE;
    }
}
