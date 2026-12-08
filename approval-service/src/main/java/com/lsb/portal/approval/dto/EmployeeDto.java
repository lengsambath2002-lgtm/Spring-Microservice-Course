package com.lsb.portal.approval.dto;

// The part of employee-service's JSON approval-service needs
public record EmployeeDto(Long id, String fullName, String email, String jobTitle, Long managerId, Boolean active) {

    public boolean isActive() {
        return active == null || active;
    }
}
