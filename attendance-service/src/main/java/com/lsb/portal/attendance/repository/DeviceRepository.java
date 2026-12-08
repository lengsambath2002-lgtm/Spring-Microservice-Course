package com.lsb.portal.attendance.repository;

import com.lsb.portal.attendance.entity.Device;
import com.lsb.portal.attendance.entity.DeviceStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DeviceRepository extends JpaRepository<Device, Long> {

    List<Device> findByEmployeeIdOrderByCreatedAtDesc(Long employeeId);

    Optional<Device> findByEmployeeIdAndDeviceId(Long employeeId, String deviceId);

    List<Device> findByDeviceId(String deviceId);

    List<Device> findByStatusOrderByCreatedAt(DeviceStatus status);

    List<Device> findAllByOrderByCreatedAtDesc();
}
