package com.lsb.portal.attendance.service;

import com.lsb.portal.attendance.dto.DeviceRegisterRequest;
import com.lsb.portal.attendance.dto.EmployeeDto;
import com.lsb.portal.attendance.entity.AttendancePolicy;
import com.lsb.portal.attendance.entity.Device;
import com.lsb.portal.attendance.entity.DeviceStatus;
import com.lsb.portal.attendance.exception.ConflictException;
import com.lsb.portal.attendance.exception.ForbiddenException;
import com.lsb.portal.attendance.exception.NotFoundException;
import com.lsb.portal.attendance.repository.DeviceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

// Devices employees scan with (bizweb DeviceService), simplified:
//   register  : same phone again → returned as it is; a phone HR rejected → 409 (unless multiple devices are allowed)
//               first phone of an employee → ACTIVE at once if the policy says so; otherwise PENDING for HR
//   approve   : ACTIVE. The same phone active for someone else is taken away from them (phone handed over).
//               Without "multiple devices" the employee's other phones are switched off.
//   reject    : INACTIVE
@Service
@RequiredArgsConstructor
public class DeviceService {

    private final DeviceRepository repository;
    private final AttendancePolicyService policies;
    private final WorkScheduleService schedules;

    @Transactional
    public Device register(EmployeeDto me, DeviceRegisterRequest r) {
        AttendancePolicy policy = policies.get();
        boolean multiple = schedules.multipleDevicesAllowed(schedules.settingOf(me.id()), policy);
        Device existing = repository.findByEmployeeIdAndDeviceId(me.id(), r.deviceId()).orElse(null);
        if (existing != null) {
            if (existing.getStatus() == DeviceStatus.INACTIVE) {
                if (!multiple) {
                    throw new ConflictException("This device was switched off by HR. Please contact HR.");
                }
                existing.setStatus(DeviceStatus.PENDING);
            }
            return existing;
        }
        Device d = new Device();
        d.setEmployeeId(me.id());
        d.setEmployeeName(me.fullName());
        d.setDeviceId(r.deviceId());
        d.setOsType(r.osType());
        d.setModel(r.model());
        d.setOsVersion(r.osVersion());
        boolean firstDevice = repository.findByEmployeeIdOrderByCreatedAtDesc(me.id()).isEmpty();
        boolean usedByOthers = repository.findByDeviceId(r.deviceId()).stream()
                .anyMatch(o -> o.getStatus() == DeviceStatus.ACTIVE);
        if (policy.isAutoApproveFirstDevice() && firstDevice && !usedByOthers) {
            d.setStatus(DeviceStatus.ACTIVE);
            d.setDecidedBy("AUTO");
        }
        return repository.save(d);
    }

    @Transactional(readOnly = true)
    public List<Device> mine(Long employeeId) {
        return repository.findByEmployeeIdOrderByCreatedAtDesc(employeeId);
    }

    @Transactional(readOnly = true)
    public List<Device> list(DeviceStatus status) {
        return status == null ? repository.findAllByOrderByCreatedAtDesc() : repository.findByStatusOrderByCreatedAt(status);
    }

    @Transactional
    public Device approve(Long id, String hr) {
        Device d = get(id);
        d.setStatus(DeviceStatus.ACTIVE);
        d.setDecidedBy(hr);
        repository.findByDeviceId(d.getDeviceId()).stream()
                .filter(o -> !o.getEmployeeId().equals(d.getEmployeeId()) && o.getStatus() == DeviceStatus.ACTIVE)
                .forEach(o -> { o.setStatus(DeviceStatus.INACTIVE); o.setDecidedBy(hr + " (handed over)"); });
        if (!schedules.multipleDevicesAllowed(schedules.settingOf(d.getEmployeeId()), policies.get())) {
            repository.findByEmployeeIdOrderByCreatedAtDesc(d.getEmployeeId()).stream()
                    .filter(o -> !o.getId().equals(d.getId()) && o.getStatus() == DeviceStatus.ACTIVE)
                    .forEach(o -> { o.setStatus(DeviceStatus.INACTIVE); o.setDecidedBy(hr + " (replaced)"); });
        }
        return d;
    }

    @Transactional
    public Device reject(Long id, String hr) {
        Device d = get(id);
        d.setStatus(DeviceStatus.INACTIVE);
        d.setDecidedBy(hr);
        return d;
    }

    @Transactional
    public void delete(Long id) {
        repository.delete(get(id));
    }

    // Before a scan: the phone must be one of the employee's ACTIVE devices
    @Transactional(readOnly = true)
    public void requireActive(Long employeeId, String deviceId) {
        if (deviceId == null || deviceId.isBlank()) {
            throw new ForbiddenException("Send the deviceId of a registered device (POST /api/attendance/devices)");
        }
        Device d = repository.findByEmployeeIdAndDeviceId(employeeId, deviceId)
                .orElseThrow(() -> new ForbiddenException("This device is not registered. Register it first."));
        if (d.getStatus() != DeviceStatus.ACTIVE) {
            throw new ForbiddenException("This device is " + d.getStatus() + ": HR must approve it first");
        }
    }

    private Device get(Long id) {
        return repository.findById(id).orElseThrow(() -> new NotFoundException("Device " + id + " not found"));
    }
}
