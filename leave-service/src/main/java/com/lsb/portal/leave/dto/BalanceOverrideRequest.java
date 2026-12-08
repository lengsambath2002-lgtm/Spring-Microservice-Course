package com.lsb.portal.leave.dto;

import jakarta.validation.constraints.PositiveOrZero;

// PUT /api/leaves/balances/{employeeId}/{year}/{type}: HR sets the entitlement by hand.
public record BalanceOverrideRequest(@PositiveOrZero double entitledDays) {
}
