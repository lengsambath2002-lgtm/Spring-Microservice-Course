package com.lsb.portal.attendance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

// A phone an employee scans with (bizweb DeviceSession). One row per (employee, device).
@Entity
@Table(name = "device", uniqueConstraints = @UniqueConstraint(columnNames = {"employee_id", "device_id"}))
@Getter
@Setter
@NoArgsConstructor
public class Device {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    private String employeeName;

    @Column(name = "device_id", nullable = false)
    private String deviceId;              // the phone's own id, sent with every scan

    private String osType;
    private String model;
    private String osVersion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DeviceStatus status = DeviceStatus.PENDING;

    private String decidedBy;

    @CreationTimestamp
    private Instant createdAt;
}
