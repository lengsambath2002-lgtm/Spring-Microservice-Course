package com.lsb.portal.attendance.service;

import com.lsb.portal.attendance.dto.AttendancePolicyDto;
import com.lsb.portal.attendance.entity.AttendancePolicy;
import com.lsb.portal.attendance.exception.BadRequestException;
import com.lsb.portal.attendance.repository.AttendancePolicyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;

// The company's attendance rules (one row). Read on every scan and report, so HR's changes apply at once.
@Service
@RequiredArgsConstructor
public class AttendancePolicyService {

    private static final PasswordEncoder ENCODER = new BCryptPasswordEncoder();

    private final AttendancePolicyRepository repository;
    private final Clock clock;

    @Transactional
    public AttendancePolicy get() {
        return repository.findById(AttendancePolicy.ID).orElseGet(() -> repository.save(new AttendancePolicy()));
    }

    @Transactional
    public AttendancePolicy update(AttendancePolicyDto dto) {
        ZoneId zone = zone(dto.timeZone());
        AttendancePolicy p = get();
        p.setTimeZone(zone.getId());
        p.setLateGraceMinutes(dto.lateGraceMinutes());
        p.setCheckOutCountsFrom(dto.checkOutCountsFrom());
        p.setMinFullTimeHours(dto.minFullTimeHours());
        p.setMinPartTimeHours(dto.minPartTimeHours());
        p.setRequireRegisteredDevice(dto.requireRegisteredDevice());
        p.setAutoApproveFirstDevice(dto.autoApproveFirstDevice());
        p.setAllowMultipleDevices(dto.allowMultipleDevices());
        p.setRequireLocation(dto.requireLocation());
        p.setIosExtraMeters(dto.iosExtraMeters());
        p.setOtherExtraMeters(dto.otherExtraMeters());
        if (dto.maxReportDays() != null) {
            p.setMaxReportDays(dto.maxReportDays());
        }
        return p;
    }

    // Blank = turn the scan key off
    @Transactional
    public AttendancePolicy setScanKey(String scanKey) {
        AttendancePolicy p = get();
        p.setScanKeyHash(scanKey == null || scanKey.isBlank() ? null : ENCODER.encode(scanKey));
        return p;
    }

    public static boolean scanKeyMatches(AttendancePolicy p, String scanKey) {
        return p.getScanKeyHash() == null || (scanKey != null && ENCODER.matches(scanKey, p.getScanKeyHash()));
    }

    public LocalDate today(AttendancePolicy p) {
        return LocalDate.now(clock.withZone(zone(p.getTimeZone())));
    }

    public LocalTime now(AttendancePolicy p) {
        return LocalTime.now(clock.withZone(zone(p.getTimeZone()))).withNano(0);
    }

    private static ZoneId zone(String id) {
        try {
            return ZoneId.of(id);
        } catch (DateTimeException e) {
            throw new BadRequestException("Unknown time zone '" + id + "', use e.g. Asia/Phnom_Penh");
        }
    }
}
