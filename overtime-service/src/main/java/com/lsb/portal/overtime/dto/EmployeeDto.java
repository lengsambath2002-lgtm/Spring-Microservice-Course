package com.lsb.portal.overtime.dto;

// The part of employee-service's JSON that overtime-service needs (other JSON fields are ignored)
public record EmployeeDto(Long id, String fullName, String email, Long managerId, String workType, Boolean active) {

    public boolean isActive() {
        return active == null || active;
    }
}
