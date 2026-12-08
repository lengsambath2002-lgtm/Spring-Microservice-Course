package com.lsb.portal.leave.dto;

// One leave type in an employee's balance for a year.
// remaining = entitled - used - pending. For types without a yearly limit, entitled and remaining are null.
public record BalanceResponse(
        Long employeeId,
        int year,
        String type,
        String typeName,
        Double entitled,
        double used,
        double pending,
        Double remaining,
        boolean manuallySet
) {
}
