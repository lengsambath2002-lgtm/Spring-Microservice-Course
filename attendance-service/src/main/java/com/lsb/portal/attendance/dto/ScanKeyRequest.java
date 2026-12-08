package com.lsb.portal.attendance.dto;

import jakarta.validation.constraints.Size;

// PUT /api/attendance/policy/scan-key. Empty or null = no scan key needed any more.
public record ScanKeyRequest(@Size(max = 200) String scanKey) {
}
