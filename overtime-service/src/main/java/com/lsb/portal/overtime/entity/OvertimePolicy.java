package com.lsb.portal.overtime.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Company-wide overtime rules: ONE row (id = 1) HR edits with PUT /api/overtime/policy.
// The limits per kind of job are in OvertimeCategory.
@Entity
@Table(name = "overtime_policy")
@Getter
@Setter
@NoArgsConstructor
public class OvertimePolicy {

    public static final long ID = 1L;

    @Id
    private Long id = ID;

    @Column(nullable = false)
    private String timeZone = "Asia/Phnom_Penh";

    // Shortest request (bizweb: under 60 minutes is refused)
    private int minMinutes = 60;

    // How far back / ahead a request may be made
    private int maxDaysInPast = 30;
    private int maxDaysInFuture = 60;

    // bizweb: one (not rejected) request per date
    private boolean oneRequestPerDay = true;

    // bizweb: on a working day, overtime starts after the employee's work schedule ends
    private boolean weekdayMustStartAfterWorkEnd = true;

    // How many levels of the employee's approval line must approve, then optionally HR
    private int approvalLevels = 2;
    private boolean requiresHrApproval = false;

    // Pending requests already use up the monthly limit (stops several requests slipping past it)
    private boolean countPendingInLimit = true;

    // Category of employees HR did not assign one to (bizweb: SW when the job type was empty)
    @Column(nullable = false)
    private String defaultCategoryCode = "SW";
}
