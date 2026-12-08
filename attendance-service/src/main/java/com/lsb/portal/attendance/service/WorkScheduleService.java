package com.lsb.portal.attendance.service;

import com.lsb.portal.attendance.dto.EmployeeSettingRequest;
import com.lsb.portal.attendance.dto.EmployeeSettingResponse;
import com.lsb.portal.attendance.dto.WorkScheduleRequest;
import com.lsb.portal.attendance.dto.WorkScheduleResponse;
import com.lsb.portal.attendance.entity.AttendancePolicy;
import com.lsb.portal.attendance.entity.EmployeeAttendanceSetting;
import com.lsb.portal.attendance.entity.WorkSchedule;
import com.lsb.portal.attendance.exception.BadRequestException;
import com.lsb.portal.attendance.exception.ConflictException;
import com.lsb.portal.attendance.exception.NotFoundException;
import com.lsb.portal.attendance.repository.EmployeeAttendanceSettingRepository;
import com.lsb.portal.attendance.repository.WorkScheduleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalTime;
import java.util.List;

// Work schedules (bizweb HourSet / WorkHourSet) and the per-employee settings that point to them.
@Service
@RequiredArgsConstructor
public class WorkScheduleService {

    private final WorkScheduleRepository schedules;
    private final EmployeeAttendanceSettingRepository settings;
    private final AttendancePolicyService policies;

    public static double hours(LocalTime start, LocalTime end) {
        return Duration.between(start, end).toMinutes() / 60.0;
    }

    @Transactional(readOnly = true)
    public List<WorkSchedule> list() {
        return schedules.findAllByOrderByName();
    }

    @Transactional(readOnly = true)
    public WorkSchedule get(Long id) {
        return schedules.findById(id).orElseThrow(() -> new NotFoundException("Work schedule " + id + " not found"));
    }

    @Transactional
    public WorkSchedule create(WorkScheduleRequest r) {
        if (schedules.existsByNameIgnoreCase(r.name().trim())) {
            throw new ConflictException("A schedule named '" + r.name().trim() + "' already exists");
        }
        WorkSchedule s = new WorkSchedule();
        apply(s, r);
        return schedules.save(s);
    }

    @Transactional
    public WorkSchedule update(Long id, WorkScheduleRequest r) {
        WorkSchedule s = get(id);
        if (schedules.existsByNameIgnoreCaseAndIdNot(r.name().trim(), id)) {
            throw new ConflictException("A schedule named '" + r.name().trim() + "' already exists");
        }
        apply(s, r);
        return s;
    }

    private void apply(WorkSchedule s, WorkScheduleRequest r) {
        validate(r, policies.get());
        s.setName(r.name().trim());
        s.setWorkType(r.workType());
        s.setStartTime(r.startTime());
        s.setEndTime(r.endTime());
        s.setActive(r.active() == null || r.active());
        s.setDefaultForWorkType(Boolean.TRUE.equals(r.defaultForWorkType()) && s.isActive());
        if (s.isDefaultForWorkType()) {                 // only one default per work type
            schedules.findByWorkTypeAndDefaultForWorkTypeTrue(r.workType()).stream()
                    .filter(other -> other != s)
                    .forEach(other -> other.setDefaultForWorkType(false));
        }
    }

    // bizweb validateTimeOrder + validateTimeDuration, with the minimum hours from the policy
    static void validate(WorkScheduleRequest r, AttendancePolicy policy) {
        if (!r.endTime().isAfter(r.startTime())) {
            throw new BadRequestException("endTime must be after startTime (night shifts across midnight are not supported)");
        }
        double hours = hours(r.startTime(), r.endTime());
        double min = "PART_TIME".equals(r.workType()) ? policy.getMinPartTimeHours() : policy.getMinFullTimeHours();
        if (hours < min) {
            throw new BadRequestException(String.format("A %s schedule must be at least %s hours (this one is %s)",
                    r.workType(), trim(min), trim(hours)));
        }
    }

    private static String trim(double d) {
        return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d);
    }

    @Transactional
    public void delete(Long id) {
        WorkSchedule s = get(id);
        if (settings.existsByScheduleId(id)) {
            throw new ConflictException("Schedule '" + s.getName() + "' is assigned to employees: move them first");
        }
        schedules.delete(s);                            // past days keep their own copy of the times
    }

    // The schedule that applies to an employee: HR's choice, else the default of their work type
    @Transactional(readOnly = true)
    public WorkSchedule scheduleFor(Long employeeId, String workType) {
        return settings.findById(employeeId)
                .map(EmployeeAttendanceSetting::getScheduleId)
                .flatMap(schedules::findById)
                .filter(WorkSchedule::isActive)
                .or(() -> schedules.findFirstByWorkTypeAndDefaultForWorkTypeTrueAndActiveTrue(workType))
                .or(() -> schedules.findFirstByWorkTypeAndDefaultForWorkTypeTrueAndActiveTrue("FULL_TIME"))
                .orElseThrow(() -> new BadRequestException("No work schedule for " + workType + ": HR must create one"));
    }

    @Transactional(readOnly = true)
    public EmployeeAttendanceSetting settingOf(Long employeeId) {
        return settings.findById(employeeId).orElseGet(() -> new EmployeeAttendanceSetting(employeeId));
    }

    public boolean multipleDevicesAllowed(EmployeeAttendanceSetting s, AttendancePolicy p) {
        return s.getAllowMultipleDevices() != null ? s.getAllowMultipleDevices() : p.isAllowMultipleDevices();
    }

    @Transactional
    public EmployeeAttendanceSetting saveSetting(Long employeeId, EmployeeSettingRequest r) {
        if (r.scheduleId() != null && !get(r.scheduleId()).isActive()) {
            throw new BadRequestException("Schedule " + r.scheduleId() + " is not active");
        }
        EmployeeAttendanceSetting s = settingOf(employeeId);
        s.setScheduleId(r.scheduleId());
        s.setAllowMultipleDevices(r.allowMultipleDevices());
        s.setExemptFromLocation(Boolean.TRUE.equals(r.exemptFromLocation()));
        return settings.save(s);
    }

    @Transactional
    public int assign(Long scheduleId, List<Long> employeeIds) {
        if (!get(scheduleId).isActive()) {
            throw new BadRequestException("Schedule " + scheduleId + " is not active");
        }
        for (Long id : employeeIds) {
            EmployeeAttendanceSetting s = settingOf(id);
            s.setScheduleId(scheduleId);
            settings.save(s);
        }
        return employeeIds.size();
    }

    @Transactional(readOnly = true)
    public EmployeeSettingResponse describe(Long employeeId, String workType) {
        EmployeeAttendanceSetting s = settingOf(employeeId);
        return new EmployeeSettingResponse(employeeId, s.getScheduleId(), s.getAllowMultipleDevices(),
                s.isExemptFromLocation(), WorkScheduleResponse.from(scheduleFor(employeeId, workType)),
                multipleDevicesAllowed(s, policies.get()));
    }
}
