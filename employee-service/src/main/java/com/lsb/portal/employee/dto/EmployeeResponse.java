package com.lsb.portal.employee.dto;

import com.lsb.portal.employee.entity.WorkType;

import java.time.LocalDate;

// What the API returns. Never return the entity itself: the DTO decides what the client sees.
// leave-service reads id, fullName, email, managerId, hireDate and workType from this JSON (its own EmployeeDto).
public record EmployeeResponse(
        Long id,
        String firstName,
        String lastName,
        String fullName,
        String email,
        String jobTitle,
        LocalDate hireDate,
        Long departmentId,
        Long managerId,
        String phone,
        String gender,
        LocalDate dateOfBirth,
        String localName,
        String education,
        WorkType workType,
        String contractType,
        LocalDate contractStart,
        LocalDate contractEnd,
        String remark,
        boolean active
) {
    // The original 9 fields (an active full-time employee without profile details)
    public EmployeeResponse(Long id, String firstName, String lastName, String fullName, String email, String jobTitle,
                            LocalDate hireDate, Long departmentId, Long managerId) {
        this(id, firstName, lastName, fullName, email, jobTitle, hireDate, departmentId, managerId,
                null, null, null, null, null, WorkType.FULL_TIME, null, null, null, null, true);
    }
}
