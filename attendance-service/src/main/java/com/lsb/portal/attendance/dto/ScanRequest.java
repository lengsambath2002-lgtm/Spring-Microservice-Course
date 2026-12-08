package com.lsb.portal.attendance.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;

// POST /api/attendance/check-in and /check-out (bizweb LocationRequest + scan key + device id).
// Which fields are required depends on the policy: location, registered device, scan key.
public record ScanRequest(
        @DecimalMin("-90") @DecimalMax("90") Double latitude,
        @DecimalMin("-180") @DecimalMax("180") Double longitude,
        @Size(max = 20) String os,                 // "ios" gets the policy's iOS extra metres
        @Size(max = 200) String deviceId,
        @Size(max = 200) String scanKey
) {
}
