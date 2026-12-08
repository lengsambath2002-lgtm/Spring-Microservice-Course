package com.lsb.portal.attendance.dto;

// The result of one day's check-in or check-out (bizweb CheckInStatus / CheckOutStatus in one enum)
public enum CheckStatus {
    NORMAL,
    LATE,           // check-in only
    EARLY,          // check-out only
    MISSED,
    IN_PROGRESS,    // today, still time to scan
    ON_LEAVE,       // approved leave covers that half of the day
    EXCUSED,        // an attendance exception from HR
    NOT_REQUIRED    // weekend, holiday or a future day
}
