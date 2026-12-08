package com.lsb.portal.attendance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import java.time.LocalTime;

// One scan of a day. source = "DEVICE" for a real scan, or "HR:<user>" for a correction.
@Embeddable
public record Scan(
        @Column(name = "scan_time", nullable = false) LocalTime time,
        @Enumerated(EnumType.STRING) @Column(name = "scan_type", nullable = false) ScanType type,
        Double latitude,
        Double longitude,
        Double distanceMeters,
        String locationName,
        String source
) {
}
