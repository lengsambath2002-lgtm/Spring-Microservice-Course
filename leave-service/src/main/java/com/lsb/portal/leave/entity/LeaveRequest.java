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
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.time.LocalDate;

// One row in leave_db.leave_request.
// employeeId / managerId are IDs only: employees live in employee-service (another database).
// We also keep a copy of the name and email, so the request is still readable
// (and notifications still work) when employee-service is down.
@Entity
@Table(name = "leave_request")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LeaveRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Long id;

    // The JWT "sub" of the employee: known even when employee-service can't be reached
    @Column(nullable = false, length = 36)
    private String employeeKeycloakId;

    private Long employeeId;            // null if employee-service was down when the request was made

    @Column(length = 101)
    private String employeeName;

    @Column(length = 100)
    private String employeeEmail;

    private Long managerId;             // who may approve; null = not known yet (fallback)

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LeaveType type;

    @Column(nullable = false)
    private LocalDate startDate;

    @Column(nullable = false)
    private LocalDate endDate;

    @Column(length = 500)
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LeaveStatus status = LeaveStatus.PENDING;

    private Long approverId;

    private Instant decidedAt;

    @CreationTimestamp
    @Column(updatable = false)
    private Instant createdAt;

    public LeaveRequest(String employeeKeycloakId, LeaveType type, LocalDate startDate, LocalDate endDate, String reason) {
        this.employeeKeycloakId = employeeKeycloakId;
        this.type = type;
        this.startDate = startDate;
        this.endDate = endDate;
        this.reason = reason;
    }

    public boolean isPending() {
        return status == LeaveStatus.PENDING;
    }

    public void decide(LeaveStatus decision, Long approverId) {
        this.status = decision;
        this.approverId = approverId;
        this.decidedAt = Instant.now();
    }
}
