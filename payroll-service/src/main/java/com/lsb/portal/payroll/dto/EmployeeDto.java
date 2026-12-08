package com.lsb.portal.payroll.dto;

// The part of employee-service's JSON we need
public record EmployeeDto(Long id, String fullName, String email, Long departmentId, String jobTitle, Boolean active) {

    public boolean isActive() {
        return !Boolean.FALSE.equals(active);
    }
}
