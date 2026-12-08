package com.lsb.portal.attendance.entity;

public enum DeviceStatus {
    PENDING,      // waiting for HR
    ACTIVE,       // may be used to scan
    INACTIVE      // rejected or switched off by HR
}
