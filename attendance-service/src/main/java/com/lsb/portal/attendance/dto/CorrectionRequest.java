package com.lsb.portal.attendance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalTime;

// PUT /api/attendance/employees/{id}/days/{date}: HR fixes a day (forgotten scan, broken phone...).
// The scans stay; HR's times are added and win over the device scans of the same type.
public record CorrectionRequest(LocalTime checkIn, LocalTime checkOut, @NotBlank @Size(max = 500) String note) {
}
