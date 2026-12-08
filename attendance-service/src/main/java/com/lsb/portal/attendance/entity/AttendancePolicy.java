package com.lsb.portal.attendance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalTime;

// The company's attendance rules: ONE row (id = 1) that HR edits with PUT /api/attendance/policy.
// Every number bizweb had hard-coded lives here, so each company can choose its own.
@Entity
@Table(name = "attendance_policy")
@Getter
@Setter
@NoArgsConstructor
public class AttendancePolicy {

    public static final long ID = 1L;

    @Id
    private Long id = ID;

    // "Today" and scan times are in this zone (the server itself runs in UTC)
    @Column(nullable = false)
    private String timeZone = "Asia/Phnom_Penh";

    // Checking in up to this many minutes after the start time is still on time (bizweb: 1)
    private int lateGraceMinutes = 1;

    // A check-out before this time does not count: the day is "missed check-out" (bizweb: 13:00)
    @Column(nullable = false)
    private LocalTime checkOutCountsFrom = LocalTime.of(13, 0);

    // Shortest schedule HR may create per work type (bizweb: 8 h full time, 4 h part time)
    private double minFullTimeHours = 8;
    private double minPartTimeHours = 4;

    // Scans must come from one of the employee's approved devices (bizweb: always)
    private boolean requireRegisteredDevice = true;
    // An employee's first device is approved at once; later ones wait for HR
    private boolean autoApproveFirstDevice = true;
    // Several active devices per employee (HR can override it per employee)
    private boolean allowMultipleDevices = false;

    // Scans must be inside an office radius (bizweb: always) ...
    private boolean requireLocation = true;
    // ... plus this many metres for iPhones, whose GPS is less precise (bizweb: 40), and for others
    private double iosExtraMeters = 40;
    private double otherExtraMeters = 0;

    // Longest date range of one attendance report (HR sets it; was a constant)
    @Column(columnDefinition = "integer default 366")
    private Integer maxReportDays = 366;

    public int maxReportDays() {
        return maxReportDays == null || maxReportDays < 1 ? 366 : maxReportDays;
    }

    // Optional QR "scan key" shown at the office; stored as a BCrypt hash and never returned
    private String scanKeyHash;
}
