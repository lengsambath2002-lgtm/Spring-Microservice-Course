package com.lsb.portal.approval.entity;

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
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

// The approval of one request (e.g. LEAVE 42). Its approvers decide in order, then HR if asked;
// HR may decide at any stage (see ApprovalSettings); one rejection ends it.
@Entity
@Table(name = "approval", uniqueConstraints = @UniqueConstraint(columnNames = {"request_type", "reference_id"}))
@Getter
@Setter
@NoArgsConstructor
public class Approval {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_type", nullable = false, length = 40)
    private String requestType;

    @Column(name = "reference_id", nullable = false)
    private Long referenceId;

    @Column(nullable = false)
    private Long employeeId;

    @Column(nullable = false)
    private String employeeKeycloakId;

    private String employeeName;

    @Column(length = 100)
    private String employeeEmail;              // notification-service tells the requester about the decision

    @Column(length = 500)
    private String summary;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ApprovalStatus status = ApprovalStatus.PENDING;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "approval_approver", joinColumns = @JoinColumn(name = "approval_id"))
    @OrderColumn(name = "position")
    private List<Approver> approvers = new ArrayList<>();

    private int currentLevel = 1;
    private Long currentApproverId;
    private boolean hrRequired;
    private boolean awaitingHr;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "approval_decision", joinColumns = @JoinColumn(name = "approval_id"))
    @OrderColumn(name = "position")
    private List<Decision> decisions = new ArrayList<>();

    @CreationTimestamp
    private Instant createdAt;

    private Instant decidedAt;

    public void start(List<Approver> line, boolean hrRequired) {
        this.approvers = new ArrayList<>(line);
        this.hrRequired = hrRequired;
        this.currentLevel = 1;
        this.currentApproverId = line.isEmpty() ? null : line.getFirst().id();
        this.awaitingHr = line.isEmpty();                    // nobody in the line: HR decides
    }

    public List<Long> approverIds() {
        return approvers.stream().map(Approver::id).toList();
    }

    public Approver currentApprover() {
        return currentApproverId == null ? null : approvers.get(currentLevel - 1);
    }

    public boolean isPending() {
        return status == ApprovalStatus.PENDING;
    }

    // The next approval would make it APPROVED
    public boolean isFinalStep() {
        return awaitingHr || (currentLevel >= approvers.size() && !hrRequired);
    }

    public void approveCurrentLevel(Long approverId, String username, String note) {
        decisions.add(new Decision(currentLevel, approverId, username, ApprovalStatus.APPROVED, note, Instant.now()));
        if (currentLevel < approvers.size()) {
            currentLevel++;
            currentApproverId = approvers.get(currentLevel - 1).id();
            return;
        }
        currentApproverId = null;
        if (hrRequired) {
            awaitingHr = true;
            return;
        }
        finish(ApprovalStatus.APPROVED);
    }

    public void rejectAtCurrentLevel(Long approverId, String username, String note) {
        decisions.add(new Decision(currentLevel, approverId, username, ApprovalStatus.REJECTED, note, Instant.now()));
        finish(ApprovalStatus.REJECTED);
    }

    public void decideByHr(ApprovalStatus decision, Long hrId, String username, String note) {
        decisions.add(new Decision(Decision.HR_LEVEL, hrId, username, decision, note, Instant.now()));
        finish(decision);
    }

    public void cancel() {
        status = ApprovalStatus.CANCELLED;
        currentApproverId = null;
        awaitingHr = false;
    }

    private void finish(ApprovalStatus decision) {
        status = decision;
        decidedAt = Instant.now();
        currentApproverId = null;
        awaitingHr = false;
    }

    public String getStage() {
        if (!isPending()) return status.name();
        if (awaitingHr) return "WAITING_HR";
        return "WAITING_MANAGER_LEVEL_" + currentLevel;
    }
}
