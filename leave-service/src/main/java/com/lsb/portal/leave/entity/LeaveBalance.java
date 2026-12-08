package com.lsb.portal.leave.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// How many days of one leave type an employee is ENTITLED to in one year.
// Used / pending / remaining days are not stored: they are summed from the leave requests,
// so they can never drift out of sync.
@Entity
@Table(name = "leave_balance",
        uniqueConstraints = @UniqueConstraint(columnNames = {"employee_id", "leave_type_code", "year"}))
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LeaveBalance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Long id;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "leave_type_code", nullable = false, length = 40)
    private String leaveTypeCode;

    @Column(nullable = false)
    private int year;

    @Column(nullable = false)
    private double entitledDays;

    // true = HR typed the number in: "initialize balances" then leaves it alone
    @Column(nullable = false)
    private boolean manuallySet;

    public LeaveBalance(Long employeeId, String leaveTypeCode, int year, double entitledDays) {
        this.employeeId = employeeId;
        this.leaveTypeCode = leaveTypeCode;
        this.year = year;
        this.entitledDays = entitledDays;
    }
}
