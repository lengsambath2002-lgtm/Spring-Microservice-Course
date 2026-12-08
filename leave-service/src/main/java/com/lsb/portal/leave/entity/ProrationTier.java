package com.lsb.portal.leave.entity;

import jakarta.persistence.Embeddable;

// For someone hired during the year: "a month with at least minWorkingDays earns `days` of annual leave".
// The highest matching tier wins; a month below every tier earns nothing.
@Embeddable
public record ProrationTier(int minWorkingDays, double days) {
}
