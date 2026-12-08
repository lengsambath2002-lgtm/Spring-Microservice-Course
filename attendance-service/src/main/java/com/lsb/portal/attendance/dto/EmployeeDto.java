package com.lsb.portal.attendance.dto;

import java.time.LocalDate;

// The part of employee-service's JSON that attendance-service needs (other JSON fields are ignored).
public record EmployeeDto(Long id, String fullName, String email, Long managerId, LocalDate hireDate,
                          String workType, Boolean active) {

    public String workTypeOrDefault() {
        return workType == null ? "FULL_TIME" : workType;
    }

    public boolean isActive() {
        return active == null || active;
    }
}
