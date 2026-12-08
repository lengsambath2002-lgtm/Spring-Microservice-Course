package com.lsb.portal.leave.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

// Company-wide leave rules. Exactly one row (id = 1); HR edits it through /api/leaves/policy.
@Entity
@Table(name = "leave_policy")
@Getter
@Setter
@NoArgsConstructor
public class LeavePolicy {

    public static final long ID = 1L;

    @Id
    private Long id = ID;

    // Days that are not working days (no leave is counted on them)
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "leave_policy_weekend", joinColumns = @JoinColumn(name = "policy_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "day_of_week", length = 10)
    private Set<DayOfWeek> weekendDays = EnumSet.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY);

    // Annual leave for part-time staff: a fixed number, no seniority bonus or proration
    @Column(nullable = false)
    private double partTimeAnnualDays = 12;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "leave_policy_seniority", joinColumns = @JoinColumn(name = "policy_id"))
    private List<SeniorityBonus> seniorityBonuses = new ArrayList<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "leave_policy_proration", joinColumns = @JoinColumn(name = "policy_id"))
    private List<ProrationTier> prorationTiers = new ArrayList<>();

    // false = an employee can't request leave that starts before today (HR can still record it)
    @Column(nullable = false)
    private boolean allowPastRequests;
}
