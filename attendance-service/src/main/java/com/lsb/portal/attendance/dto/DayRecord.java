package com.lsb.portal.attendance.dto;

import com.lsb.portal.attendance.entity.Scan;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

// One day of one employee, worked out from the scans and the rules (nothing here is stored)
public record DayRecord(
        LocalDate date,
        DayType dayType,
        String holidayName,
        LeavePart leave,
        String leaveType,
        String exceptionReason,
        LocalTime startTime,
        LocalTime endTime,
        LocalTime checkIn,
        CheckStatus checkInStatus,
        long lateMinutes,
        LocalTime checkOut,
        CheckStatus checkOutStatus,
        long earlyMinutes,
        String note,
        List<Scan> scans
) {
    public enum DayType { WORKDAY, WEEKEND, HOLIDAY }

    public enum LeavePart {
        NONE, MORNING, AFTERNOON, FULL_DAY;

        public double days() {
            return switch (this) {
                case NONE -> 0;
                case MORNING, AFTERNOON -> 0.5;
                case FULL_DAY -> 1;
            };
        }
    }
}
