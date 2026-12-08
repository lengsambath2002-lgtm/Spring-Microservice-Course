package com.lsb.portal.attendance.service;

import com.lsb.portal.attendance.dto.AttendanceReport;
import com.lsb.portal.attendance.dto.CorrectionRequest;
import com.lsb.portal.attendance.dto.DayRecord;
import com.lsb.portal.attendance.dto.EmployeeDto;
import com.lsb.portal.attendance.dto.EmployeeTotals;
import com.lsb.portal.attendance.dto.LeaveDto;
import com.lsb.portal.attendance.dto.ScanRequest;
import com.lsb.portal.attendance.dto.ScanResponse;
import com.lsb.portal.attendance.dto.Totals;
import com.lsb.portal.attendance.entity.Attendance;
import com.lsb.portal.attendance.entity.AttendanceException;
import com.lsb.portal.attendance.entity.AttendancePolicy;
import com.lsb.portal.attendance.entity.EmployeeAttendanceSetting;
import com.lsb.portal.attendance.entity.Scan;
import com.lsb.portal.attendance.entity.ScanType;
import com.lsb.portal.attendance.entity.WorkSchedule;
import com.lsb.portal.attendance.exception.BadRequestException;
import com.lsb.portal.attendance.exception.ForbiddenException;
import com.lsb.portal.attendance.repository.AttendanceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

// Check-in / check-out (bizweb recordScanCheckIn / recordScanCheckOut) and the attendance reports.
@Service
@RequiredArgsConstructor
public class AttendanceService {


    private final AttendanceRepository repository;
    private final AttendancePolicyService policies;
    private final WorkScheduleService schedules;
    private final OfficeLocationService locations;
    private final DeviceService devices;
    private final AttendanceExceptionService exceptions;
    private final EmployeeLookup employees;
    private final LeaveLookup leaves;

    // ---------- scans ----------

    @Transactional
    public ScanResponse scan(ScanType type, ScanRequest r) {
        EmployeeDto me = employees.me();
        if (!me.isActive()) {
            throw new ForbiddenException("Your employee profile is deactivated");
        }
        AttendancePolicy policy = policies.get();
        EmployeeAttendanceSetting setting = schedules.settingOf(me.id());

        if (policy.isRequireRegisteredDevice()) {
            devices.requireActive(me.id(), r.deviceId());
        }
        if (!AttendancePolicyService.scanKeyMatches(policy, r.scanKey())) {
            throw new BadRequestException("Invalid scan key");
        }

        Double distance = null;
        String locationName = null;
        boolean locationNeeded = policy.isRequireLocation() && !setting.isExemptFromLocation();
        if (r.latitude() != null && r.longitude() != null) {
            OfficeLocationService.Nearest nearest = locations.nearest(r.latitude(), r.longitude()).orElse(null);
            if (nearest == null && locationNeeded) {
                throw new BadRequestException("No office location is set up yet: ask HR");
            }
            if (nearest != null) {
                double extra = "ios".equalsIgnoreCase(r.os()) ? policy.getIosExtraMeters() : policy.getOtherExtraMeters();
                double allowed = nearest.location().getRadiusMeters() + extra;
                if (locationNeeded && nearest.distanceMeters() > allowed) {
                    throw new BadRequestException(String.format(
                            "You're %.0fm from %s, outside the allowed zone (limit: %.0fm)",
                            nearest.distanceMeters(), nearest.location().getName(), allowed));
                }
                distance = Math.round(nearest.distanceMeters() * 10) / 10.0;
                locationName = nearest.location().getName();
            }
        } else if (locationNeeded) {
            throw new BadRequestException("latitude and longitude are required");
        }

        LocalDate today = policies.today(policy);
        LocalTime now = policies.now(policy);
        Attendance day = repository.findByEmployeeIdAndDate(me.id(), today)
                .orElseGet(() -> new Attendance(me.id(), me.fullName(), today,
                        schedules.scheduleFor(me.id(), me.workTypeOrDefault())));
        day.getScans().add(new Scan(now, type, r.latitude(), r.longitude(), distance, locationName, DayEvaluator.DEVICE));
        day = repository.save(day);
        return new ScanResponse(day.getId(), today, type, now, locationName, distance, day.getScans().size());
    }

    // HR fixes a day: the scans stay, HR's times are added and win (see DayEvaluator.pick)
    @Transactional
    public DayRecord correct(Long employeeId, LocalDate date, CorrectionRequest r, String hr) {
        if (r.checkIn() == null && r.checkOut() == null) {
            throw new BadRequestException("Give checkIn, checkOut or both");
        }
        if (r.checkIn() != null && r.checkOut() != null && !r.checkOut().isAfter(r.checkIn())) {
            throw new BadRequestException("checkOut must be after checkIn");
        }
        EmployeeDto employee = employees.employee(employeeId);
        AttendancePolicy policy = policies.get();
        if (date.isAfter(policies.today(policy))) {
            throw new BadRequestException("Can't correct a day in the future");
        }
        Attendance day = repository.findByEmployeeIdAndDate(employeeId, date)
                .orElseGet(() -> new Attendance(employeeId, employee.fullName(), date,
                        schedules.scheduleFor(employeeId, employee.workTypeOrDefault())));
        String source = DayEvaluator.HR_PREFIX + hr;
        if (r.checkIn() != null) {
            day.getScans().add(new Scan(r.checkIn().withNano(0), ScanType.CHECK_IN, null, null, null, null, source));
        }
        if (r.checkOut() != null) {
            day.getScans().add(new Scan(r.checkOut().withNano(0), ScanType.CHECK_OUT, null, null, null, null, source));
        }
        day.setNote(r.note().trim());
        repository.save(day);
        return report(employee, date, date, leaves.approvedLeaves(date, date)).days().getFirst();
    }

    // ---------- reports ----------

    @Transactional(readOnly = true)
    public AttendanceReport myReport(LocalDate from, LocalDate to) {
        checkRange(from, to, policies.get().maxReportDays());
        EmployeeDto me = employees.me();
        return report(me, from, to, leaves.myApprovedLeaves());
    }

    @Transactional(readOnly = true)
    public AttendanceReport employeeReport(Long employeeId, LocalDate from, LocalDate to) {
        checkRange(from, to, policies.get().maxReportDays());
        EmployeeDto employee = employees.employee(employeeId);
        return report(employee, from, to, leaves.approvedLeaves(from, to));
    }

    // HR: totals of every active employee
    @Transactional(readOnly = true)
    public List<EmployeeTotals> companyReport(LocalDate from, LocalDate to) {
        checkRange(from, to, policies.get().maxReportDays());
        AttendancePolicy policy = policies.get();
        WorkCalendar calendar = leaves.calendar(from, to);
        Map<Long, List<LeaveDto>> leavesBy = leaves.approvedLeaves(from, to).stream()
                .filter(l -> l.employeeId() != null)
                .collect(Collectors.groupingBy(LeaveDto::employeeId));
        Map<Long, List<Attendance>> daysBy = repository.findByDateBetweenOrderByDate(from, to).stream()
                .collect(Collectors.groupingBy(Attendance::getEmployeeId));
        Map<Long, List<AttendanceException>> excusedBy = exceptions.list(from, to).stream()
                .collect(Collectors.groupingBy(AttendanceException::getEmployeeId));
        List<EmployeeTotals> result = new ArrayList<>();
        for (EmployeeDto e : employees.all()) {
            if (!e.isActive()) {
                continue;
            }
            List<DayRecord> days = days(e, from, to, policy, calendar, leavesBy.getOrDefault(e.id(), List.of()),
                    daysBy.getOrDefault(e.id(), List.of()), excusedBy.getOrDefault(e.id(), List.of()));
            result.add(new EmployeeTotals(e.id(), e.fullName(), Totals.of(days)));
        }
        return result;
    }

    private AttendanceReport report(EmployeeDto e, LocalDate from, LocalDate to, List<LeaveDto> approvedLeaves) {
        AttendancePolicy policy = policies.get();
        WorkCalendar calendar = leaves.calendar(from, to);
        List<LeaveDto> own = approvedLeaves.stream().filter(l -> e.id().equals(l.employeeId())).toList();
        List<DayRecord> days = days(e, from, to, policy, calendar, own,
                repository.findByEmployeeIdAndDateBetweenOrderByDate(e.id(), from, to),
                exceptions.of(e.id(), from, to));
        return new AttendanceReport(e.id(), e.fullName(), from, to, Totals.of(days), days);
    }

    private List<DayRecord> days(EmployeeDto e, LocalDate from, LocalDate to, AttendancePolicy policy,
                                 WorkCalendar calendar, List<LeaveDto> approvedLeaves,
                                 List<Attendance> attendances, List<AttendanceException> excused) {
        LocalDate today = policies.today(policy);
        LocalTime now = policies.now(policy);
        WorkSchedule schedule = schedules.scheduleFor(e.id(), e.workTypeOrDefault());
        Map<LocalDate, Attendance> byDate = attendances.stream()
                .collect(Collectors.toMap(Attendance::getDate, Function.identity(), (a, b) -> a));
        List<DayRecord> days = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            LocalDate day = d;
            String reason = excused.stream().filter(x -> x.covers(day)).map(AttendanceException::getReason)
                    .findFirst().orElse(null);
            days.add(DayEvaluator.evaluate(day, today, now, calendar, LeaveDays.on(day, approvedLeaves), reason,
                    byDate.get(day), schedule.getStartTime(), schedule.getEndTime(), policy));
        }
        return days;
    }

    static void checkRange(LocalDate from, LocalDate to, int maxDays) {
        if (to.isBefore(from)) {
            throw new BadRequestException("'to' must not be before 'from'");
        }
        if (ChronoUnit.DAYS.between(from, to) >= maxDays) {
            throw new BadRequestException("At most " + maxDays + " days per report (policy maxReportDays)");
        }
    }
}
