package com.lsb.portal.attendance.dto;

import com.lsb.portal.attendance.entity.ScanType;

import java.time.LocalDate;
import java.time.LocalTime;

public record ScanResponse(Long attendanceId, LocalDate date, ScanType type, LocalTime time,
                           String locationName, Double distanceMeters, int scansToday) {
}
