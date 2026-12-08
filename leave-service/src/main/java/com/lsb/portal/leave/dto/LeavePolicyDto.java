package com.lsb.portal.leave.dto;

import com.lsb.portal.leave.entity.LeavePolicy;
import com.lsb.portal.leave.entity.ProrationTier;
import com.lsb.portal.leave.entity.SeniorityBonus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.time.DayOfWeek;
import java.util.List;
import java.util.Set;

// GET and PUT /api/leaves/policy: the company-wide leave rules HR can change.
public record LeavePolicyDto(
        @NotNull Set<DayOfWeek> weekendDays,
        @PositiveOrZero double partTimeAnnualDays,
        @NotNull @Valid List<SeniorityBonus> seniorityBonuses,
        @NotNull @Valid List<ProrationTier> prorationTiers,
        boolean allowPastRequests
) {
    public static LeavePolicyDto from(LeavePolicy p) {
        return new LeavePolicyDto(p.getWeekendDays(), p.getPartTimeAnnualDays(),
                List.copyOf(p.getSeniorityBonuses()), List.copyOf(p.getProrationTiers()), p.isAllowPastRequests());
    }
}
