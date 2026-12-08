package com.lsb.portal.leave.dto;

import java.time.LocalDate;

// The part of employee-service's JSON that leave-service needs (unknown JSON fields are ignored).
// A copy, not a shared library: each service owns its own view of the data.
public record EmployeeDto(Long id, String fullName, String email, Long managerId, LocalDate hireDate, String workType) {

    public EmployeeDto(Long id, String fullName, String email, Long managerId) {
        this(id, fullName, email, managerId, null, null);
    }

    public EmployeeDto(Long id, String fullName, String email, Long managerId, LocalDate hireDate) {
        this(id, fullName, email, managerId, hireDate, null);
    }

    // Returned by the circuit-breaker fallback when employee-service can't be reached
    public static EmployeeDto unknown() {
        return new EmployeeDto(null, null, null, null, null, null);
    }

    public boolean isKnown() {
        return id != null;
    }

    public boolean isPartTime() {
        return "PART_TIME".equals(workType);
    }
}
