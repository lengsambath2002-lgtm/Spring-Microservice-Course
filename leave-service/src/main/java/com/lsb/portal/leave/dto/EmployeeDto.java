package com.lsb.portal.leave.dto;

// The part of employee-service's JSON that leave-service needs (unknown JSON fields are ignored).
// A copy, not a shared library: each service owns its own view of the data.
public record EmployeeDto(Long id, String fullName, String email, Long managerId) {

    // Returned by the circuit-breaker fallback when employee-service can't be reached
    public static EmployeeDto unknown() {
        return new EmployeeDto(null, null, null, null);
    }

    public boolean isKnown() {
        return id != null;
    }
}
