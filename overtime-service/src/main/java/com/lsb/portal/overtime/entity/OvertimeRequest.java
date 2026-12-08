package com.lsb.portal.overtime.entity;

import com.lsb.portal.overtime.dto.ApprovalSnapshot;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

// One overtime request (bizweb Overtime). Its approval runs in approval-service (the employee's approval
// line level by level, then HR if the policy asks; one rejection ends it); the approval fields here are a
// copy of it (applyApproval), kept for the reads and the response.
@Entity
@Table(name = "overtime_request")
@Getter
@Setter
@NoArgsConstructor
public class OvertimeRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String employeeKeycloakId;

    @Column(nullable = false)
    private Long employeeId;

    private String employeeName;

    @Column(name = "work_date", nullable = false)
    private LocalDate date;

    @Column(nullable = false)
    private LocalTime startTime;

    @Column(nullable = false)
    private LocalTime endTime;

    private int minutes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DayType dayType;

    private String categoryCode;

    @Column(length = 1000)
    private String reason;

    @Column(length = 1000)
    private String justification;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OvertimeStatus status = OvertimeStatus.PENDING;

    private Long approvalId;            // the approval in approval-service

    // Optimistic locking: the event listener and the request thread may both copy the same change
    @Version
    @Column(columnDefinition = "bigint default 0")
    private Long version;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "overtime_request_approver", joinColumns = @JoinColumn(name = "request_id"))
    @OrderColumn(name = "position")
    @Column(name = "approver_id")
    private List<Long> approverIds = new ArrayList<>();

    private int currentLevel = 1;
    private Long currentApproverId;
    private boolean hrApprovalRequired;
    private boolean awaitingHr;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "overtime_request_approval", joinColumns = @JoinColumn(name = "request_id"))
    @OrderColumn(name = "position")
    private List<OvertimeApproval> approvals = new ArrayList<>();

    private Instant decidedAt;

    @CreationTimestamp
    private Instant createdAt;

    public void setTimes(LocalTime start, LocalTime end) {
        this.startTime = start;
        this.endTime = end;
        this.minutes = (int) Duration.between(start, end).toMinutes();
    }

    public boolean isPending() {
        return status == OvertimeStatus.PENDING;
    }

    // Copies approval-service's state (answer of our call or an approval.overtime event; both may come).
    // Returns false when nothing changed, the snapshot is older, or the request is no longer pending.
    public boolean applyApproval(ApprovalSnapshot a) {
        if (approvalId != null && !approvalId.equals(a.id())) {
            return false;
        }
        if (!isPending()) {
            return false;
        }
        List<ApprovalSnapshot.Decision> decisions = a.decisions();
        if (approvalId != null && decisions.size() < approvals.size()) {
            return false;                                    // an older event arrived late
        }
        boolean unchanged = a.id().equals(approvalId) && decisions.size() == approvals.size()
                && "PENDING".equals(a.status()) && Objects.equals(currentApproverId, a.currentApproverId())
                && awaitingHr == a.awaitingHr() && approverIds.equals(a.approverIds());
        if (unchanged) {
            return false;
        }
        approvalId = a.id();
        approverIds = new ArrayList<>(a.approverIds());
        hrApprovalRequired = a.hrRequired();
        currentLevel = a.currentLevel();
        currentApproverId = a.currentApproverId();
        awaitingHr = a.awaitingHr();
        approvals = new ArrayList<>(decisions.stream()
                .map(d -> new OvertimeApproval(d.level(), d.approverId(), d.approverUsername(),
                        OvertimeStatus.valueOf(d.decision()), d.note(), d.decidedAt()))
                .toList());
        switch (a.status()) {
            case "APPROVED", "REJECTED" -> {
                status = OvertimeStatus.valueOf(a.status());
                decidedAt = a.decidedAt() != null ? a.decidedAt() : Instant.now();
                currentApproverId = null;
                awaitingHr = false;
            }
            case "CANCELLED" -> cancel();
            default -> { }
        }
        return true;
    }

    public void cancel() {
        status = OvertimeStatus.CANCELLED;
        currentApproverId = null;
        awaitingHr = false;
    }

    public String getStage() {
        if (!isPending()) return status.name();
        if (awaitingHr) return "WAITING_HR";
        return "WAITING_MANAGER_LEVEL_" + currentLevel;
    }
}
