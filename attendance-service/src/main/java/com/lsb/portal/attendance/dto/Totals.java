package com.lsb.portal.attendance.dto;

import java.util.List;

// Counts over a period (bizweb's lateIn / missIn / earlyOut / missOut / lateTime / earlyOutTime)
public record Totals(int workdays, int present, int lateCount, long lateMinutes, int missedCheckIn,
                     int earlyCount, long earlyMinutes, int missedCheckOut, double leaveDays, int excusedDays) {

    public static Totals of(List<DayRecord> days) {
        int workdays = 0, present = 0, late = 0, missedIn = 0, early = 0, missedOut = 0, excused = 0;
        long lateMinutes = 0, earlyMinutes = 0;
        double leave = 0;
        for (DayRecord d : days) {
            if (d.dayType() != DayRecord.DayType.WORKDAY || d.checkInStatus() == CheckStatus.NOT_REQUIRED) {
                continue;                                    // weekend, holiday, or still in the future
            }
            workdays++;
            if (d.checkIn() != null || d.checkOut() != null) present++;
            if (d.checkInStatus() == CheckStatus.LATE) { late++; lateMinutes += d.lateMinutes(); }
            if (d.checkInStatus() == CheckStatus.MISSED) missedIn++;
            if (d.checkOutStatus() == CheckStatus.EARLY) { early++; earlyMinutes += d.earlyMinutes(); }
            if (d.checkOutStatus() == CheckStatus.MISSED) missedOut++;
            if (d.checkInStatus() == CheckStatus.EXCUSED) excused++;
            leave += d.leave().days();
        }
        return new Totals(workdays, present, late, lateMinutes, missedIn, early, earlyMinutes, missedOut, leave, excused);
    }
}
