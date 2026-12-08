package com.lsb.portal.approval.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// One level of an employee's approval line, set by HR (moved here from employee-service).
// requestType = LEAVE, OVERTIME... or ALL for the line used by every type without its own.
@Entity
@Table(name = "approval_step", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"employee_id", "request_type", "level"}),
        @UniqueConstraint(columnNames = {"employee_id", "request_type", "approver_id"})})
@Getter
@Setter
@NoArgsConstructor
public class ApprovalStep {

    public static final String ALL = "ALL";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "request_type", nullable = false, length = 40)
    private String requestType;

    @Column(nullable = false)
    private int level;

    @Column(name = "approver_id", nullable = false)
    private Long approverId;

    public ApprovalStep(Long employeeId, String requestType, int level, Long approverId) {
        this.employeeId = employeeId;
        this.requestType = requestType;
        this.level = level;
        this.approverId = approverId;
    }
}
