package com.lsb.portal.leave.entity;

// PENDING ──approve──► APPROVED
//    │──────reject───► REJECTED
//    └──────cancel───► CANCELLED      (only PENDING requests can change)
public enum LeaveStatus {
    PENDING,
    APPROVED,
    REJECTED,
    CANCELLED
}
