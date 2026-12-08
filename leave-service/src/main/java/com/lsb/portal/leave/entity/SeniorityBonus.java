package com.lsb.portal.leave.entity;

import jakarta.persistence.Embeddable;

// "After minYears of service, add bonusDays to annual leave". The highest matching tier wins.
@Embeddable
public record SeniorityBonus(int minYears, double bonusDays) {
}
