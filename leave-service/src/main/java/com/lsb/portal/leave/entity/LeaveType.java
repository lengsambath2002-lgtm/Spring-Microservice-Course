package com.lsb.portal.leave.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// A kind of leave (ANNUAL_LEAVE, SICK_LEAVE, ...). A table, not an enum: HR adds and changes
// types at runtime through /api/leaves/types, no redeploy needed.
@Entity
@Table(name = "leave_type")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LeaveType {

    @Id
    @Column(length = 40)
    private String code;                    // e.g. ANNUAL_LEAVE: what clients send as "type"

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 300)
    private String description;

    // Days per year every employee gets (before the annual-leave rules in LeavePolicy)
    @Column(nullable = false)
    private double defaultDays;

    // Limits for ONE request, in working days (null = no limit)
    private Double minDaysPerRequest;
    private Double maxDaysPerRequest;

    // How many managers up the chain must approve: 1 = direct manager, 2 = also their manager...
    @Column(nullable = false)
    private int approvalLevels = 1;

    // After the managers, HR must also approve (e.g. sick leave needs a certificate)
    @Column(nullable = false)
    private boolean requiresHrApproval;

    // false = no yearly limit (e.g. work-related leave): the balance is not checked
    @Column(nullable = false)
    private boolean deductsBalance = true;

    // true = the seniority bonus and mid-year proration from LeavePolicy apply (annual leave)
    @Column(nullable = false)
    private boolean annualLeaveRules;

    @Column(nullable = false)
    private boolean active = true;          // inactive types can't be requested; old requests keep them

    public LeaveType(String code, String name) {
        this.code = code;
        this.name = name;
    }
}
