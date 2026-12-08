package com.lsb.portal.leave.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

// Audit trail: one row for every change to a leave request (who, when, from which status to which).
@Entity
@Table(name = "leave_history")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LeaveHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long leaveId;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private LeaveStatus fromStatus;          // null when the request is created

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LeaveStatus toStatus;

    @Column(nullable = false, length = 40)
    private String action;                   // REQUESTED, APPROVED_LEVEL_1, APPROVED_BY_HR, REJECTED_LEVEL_2, CANCELLED...

    @Column(length = 100)
    private String actor;                    // username from the JWT

    @Column(length = 500)
    private String note;

    @CreationTimestamp
    @Column(updatable = false)
    private Instant at;

    public LeaveHistory(Long leaveId, LeaveStatus fromStatus, LeaveStatus toStatus, String action,
                        String actor, String note) {
        this.leaveId = leaveId;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.action = action;
        this.actor = actor;
        this.note = note;
    }
}
