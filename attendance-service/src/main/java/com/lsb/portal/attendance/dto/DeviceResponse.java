package com.lsb.portal.attendance.dto;

import com.lsb.portal.attendance.entity.Device;
import com.lsb.portal.attendance.entity.DeviceStatus;

import java.time.Instant;

public record DeviceResponse(Long id, Long employeeId, String employeeName, String deviceId, String osType,
                             String model, String osVersion, DeviceStatus status, String decidedBy, Instant createdAt) {

    public static DeviceResponse from(Device d) {
        return new DeviceResponse(d.getId(), d.getEmployeeId(), d.getEmployeeName(), d.getDeviceId(), d.getOsType(),
                d.getModel(), d.getOsVersion(), d.getStatus(), d.getDecidedBy(), d.getCreatedAt());
    }
}
