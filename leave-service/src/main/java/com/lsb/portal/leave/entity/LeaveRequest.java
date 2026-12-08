package com.lsb.portal.leave.entity;

import com.lsb.portal.leave.dto.ApprovalSnapshot;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

// One row in leave_db.leave_request.
// employeeId / approver ids are IDs only: employees live in employee-service (another database).
// We also keep a copy of the name and email, so the request is still readable
// (and notifications still work) when employee-service is down.
//
// Approval line (ported from bizweb HRMS): the request walks up the manager chain.
//   approverIds = [direct manager, their manager, ...]   (as many as the leave type's approvalLevels)
//   currentLevel = whose turn it is (1 = approverIds[0]); every level must approve in order.
//   If the leave type requires HR, the request then waits for HR (awaitingHr).
//   One rejection at any level ends it. HR can approve or reject at any stage (final).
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

    private Long managerId;             // level-1 approver (direct manager); null = not known yet (fallback)

    @Column(name = "leave_type_code", length = 40)
    private String leaveTypeCode;

    @Column(nullable = false)
    private LocalDate startDate;

    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private Shift startShift = Shift.MORNING;

    @Column(nullable = false)
    private LocalDate endDate;

    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private Shift endShift = Shift.AFTERNOON;

    // Working days taken (weekends and holidays not counted, half days = 0.5)
    private Double days;

    @Column(length = 500)
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LeaveStatus status = LeaveStatus.PENDING;

    // ---- approval line: a copy of the approval in approval-service ----
    private Long approvalId;            // null = not created yet (approval-service was down)

    // Optimistic locking: the event listener and the request thread may both copy the same change
    @Version
    @Column(columnDefinition = "bigint default 0")
    private Long version;

    @ElementCollection
    @CollectionTable(name = "leave_request_approver", joinColumns = @JoinColumn(name = "leave_id"))
    @OrderColumn(name = "position")
    @Column(name = "approver_id")
    private List<Long> approverIds = new ArrayList<>();

    private Integer currentLevel = 1;

    private Long currentApproverId;     // the manager who must act now (null: waiting for HR, or decided)

    private Boolean hrApprovalRequired = false;

    private Boolean awaitingHr = false;

    @ElementCollection
    @CollectionTable(name = "leave_request_approval", joinColumns = @JoinColumn(name = "leave_id"))
    @OrderColumn(name = "position")
    private List<LeaveApproval> approvals = new ArrayList<>();

    // ---- final decision ----
    private Long approverId;            // who made the final decision (employee id; null if HR without profile)

    private Instant decidedAt;

    @CreationTimestamp
    @Column(updatable = false)
    private Instant createdAt;

    public LeaveRequest(String employeeKeycloakId, String leaveTypeCode, LocalDate startDate, Shift startShift,
                        LocalDate endDate, Shift endShift, String reason) {
        this.employeeKeycloakId = employeeKeycloakId;
        this.leaveTypeCode = leaveTypeCode;
        this.startDate = startDate;
        this.startShift = startShift;
        this.endDate = endDate;
        this.endShift = endShift;
        this.reason = reason;
    }

    public boolean isPending() {
        return status == LeaveStatus.PENDING;
    }

    public boolean isAwaitingHr() {
        return Boolean.TRUE.equals(awaitingHr);
    }

    public boolean isHrApprovalRequired() {
        return Boolean.TRUE.equals(hrApprovalRequired);
    }

    public int getCurrentLevel() {
        return currentLevel == null ? 1 : currentLevel;
    }

    // Copies the state of its approval in approval-service onto this request (from the answer of a call,
    // or from an approval.leave event; both may arrive, so it is idempotent).
    // Returns false when nothing changed or the snapshot is older than what we have.
    public boolean applyApproval(ApprovalSnapshot a) {
        if (approvalId != null && !approvalId.equals(a.id())) {
            return false;                                    // another approval: not ours
        }
        if (!isPending()) {
            return false;                                    // already decided or cancelled here
        }
        List<ApprovalSnapshot.Decision> decisions = a.decisions() == null ? List.of() : a.decisions();
        if (approvalId != null && decisions.size() < approvals.size()) {
            return false;                                    // an older event arrived late
        }
        boolean unchanged = a.id().equals(approvalId) && decisions.size() == approvals.size()
                && "PENDING".equals(a.status()) && Objects.equals(currentApproverId, a.currentApproverId())
                && isAwaitingHr() == a.awaitingHr() && approverIds.equals(a.approverIds());
        if (unchanged) {
            return false;
        }
        approvalId = a.id();
        approverIds = new ArrayList<>(a.approverIds());
        managerId = approverIds.isEmpty() ? null : approverIds.getFirst();
        hrApprovalRequired = a.hrRequired();
        currentLevel = a.currentLevel();
        currentApproverId = a.currentApproverId();
        awaitingHr = a.awaitingHr();
        approvals = new ArrayList<>(decisions.stream()
                .map(d -> new LeaveApproval(d.level(), d.approverId(), d.approverUsername(),
                        LeaveStatus.valueOf(d.decision()), d.note(), d.decidedAt()))
                .toList());
        switch (a.status()) {
            case "APPROVED", "REJECTED" -> {
                status = LeaveStatus.valueOf(a.status());
                approverId = decisions.isEmpty() ? null : decisions.getLast().approverId();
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
        this.status = LeaveStatus.CANCELLED;
        this.currentApproverId = null;
        this.awaitingHr = false;
    }

    // Human-readable stage, e.g. WAITING_MANAGER_LEVEL_2, WAITING_HR, APPROVED
    public String getStage() {
        if (!isPending()) {
            return status.name();
        }
        if (isAwaitingHr()) {
            return "WAITING_HR";
        }
        if (approvalId == null || currentApproverId == null) {
            return "WAITING_APPROVER_LOOKUP";     // approval-service / employee-service was down: started later
        }
        return "WAITING_MANAGER_LEVEL_" + getCurrentLevel();
    }
}
