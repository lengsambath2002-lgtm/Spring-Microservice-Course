package com.lsb.portal.department.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// What the client sends on POST and PUT. @Valid in the controller checks these rules (400 if broken).
public record DepartmentRequest(
        @NotBlank @Size(max = 20) String code,
        @NotBlank @Size(max = 100) String name,
        @Size(max = 500) String description
) {
}
