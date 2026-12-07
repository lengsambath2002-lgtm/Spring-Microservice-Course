package com.lsb.portal.employee.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

// What HR sends on POST and PUT. @Valid in the controller checks these rules (400 if broken).
public record EmployeeRequest(
        @NotBlank @Size(max = 50) String firstName,
        @NotBlank @Size(max = 50) String lastName,
        @NotBlank @Email @Size(max = 100) String email,
        @Size(max = 100) String jobTitle,
        @PastOrPresent LocalDate hireDate,
        Long departmentId,
        Long managerId,
        @Size(max = 36) String keycloakId      // optional: the Keycloak user id, to link a login to this employee
) {
}
