package com.lsb.portal.employee.dto;

import com.lsb.portal.employee.entity.WorkType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

// What HR sends on POST and PUT. @Valid in the controller checks these rules (400 if broken).
// Everything after keycloakId is optional HR profile data (ported from bizweb HRMS).
public record EmployeeRequest(
        @NotBlank @Size(max = 50) String firstName,
        @NotBlank @Size(max = 50) String lastName,
        @NotBlank @Email @Size(max = 100) String email,
        @Size(max = 100) String jobTitle,
        @PastOrPresent LocalDate hireDate,
        Long departmentId,
        Long managerId,
        @Size(max = 36) String keycloakId,     // optional: the Keycloak user id, to link a login to this employee
        @Size(max = 30) String phone,
        @Size(max = 10) String gender,
        @Past LocalDate dateOfBirth,
        @Size(max = 100) String localName,
        @Size(max = 100) String education,
        WorkType workType,                     // null = FULL_TIME
        @Size(max = 50) String contractType,
        LocalDate contractStart,
        LocalDate contractEnd,
        @Size(max = 500) String remark
) {
    // The original 8 fields, so existing callers and tests keep working
    public EmployeeRequest(String firstName, String lastName, String email, String jobTitle, LocalDate hireDate,
                           Long departmentId, Long managerId, String keycloakId) {
        this(firstName, lastName, email, jobTitle, hireDate, departmentId, managerId, keycloakId,
                null, null, null, null, null, null, null, null, null, null);
    }
}
