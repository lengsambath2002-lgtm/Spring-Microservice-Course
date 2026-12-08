package com.lsb.portal.attendance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DeviceRegisterRequest(
        @NotBlank @Size(max = 200) String deviceId,
        @Size(max = 20) String osType,
        @Size(max = 100) String model,
        @Size(max = 50) String osVersion
) {
}
