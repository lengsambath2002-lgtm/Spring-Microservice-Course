package com.lsb.portal.employee.dto;

import java.time.LocalDate;

// What the API returns. Never return the entity itself: the DTO decides what the client sees.
// leave-service reads id, fullName, email and managerId from this JSON (its own EmployeeDto).
public record EmployeeResponse(
        Long id,
        String firstName,
        String lastName,
        String fullName,
        String email,
        String jobTitle,
        LocalDate hireDate,
        Long departmentId,
        Long managerId
) {
}
