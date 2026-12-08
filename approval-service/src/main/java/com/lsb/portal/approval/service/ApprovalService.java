package com.lsb.portal.approval.service;

import com.lsb.portal.approval.dto.ApprovalResponse;
import com.lsb.portal.approval.dto.CreateApprovalRequest;
import com.lsb.portal.approval.dto.EmployeeDto;
import com.lsb.portal.approval.entity.Approval;
import com.lsb.portal.approval.entity.ApprovalSettings;
import com.lsb.portal.approval.entity.ApprovalStatus;
import com.lsb.portal.approval.entity.Approver;
import com.lsb.portal.approval.entity.RequestType;
import com.lsb.portal.approval.exception.ConflictException;
import com.lsb.portal.approval.exception.ForbiddenException;
import com.lsb.portal.approval.exception.NotFoundException;
import com.lsb.portal.approval.messaging.ApprovalChangedEvent;
import com.lsb.portal.approval.messaging.ApprovalEventPublisher;
import com.lsb.portal.approval.repository.ApprovalRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

// The approval workflow of every request type (before: copied in leave-service and overtime-service).
@Service
@RequiredArgsConstructor
public class ApprovalService {

    private final ApprovalRepository repository;
    private final ApprovalLineService lines;
    private final ApprovalSettingsService settings;
    private final EmployeeLookup employees;
    private final SourceCheck sourceCheck;
    private final ApprovalEventPublisher events;

    // Called by the owning service. The same (type, referenceId) again returns the existing approval.
    // Allowed for the employee themself (their own request) or a MANAGER / HR (an approval made late).
    @Transactional
    public ApprovalResponse create(CreateApprovalRequest r, Jwt caller, boolean managerOrHr) {
        RequestType type = settings.activeType(r.requestType());
        var existing = repository.findByRequestTypeAndReferenceId(type.getCode(), r.referenceId());
        if (existing.isPresent()) {
            return ApprovalResponse.from(existing.get());
        }
        boolean self = caller.getSubject().equals(r.employeeKeycloakId());
        if (self) {
            if (!employees.me().id().equals(r.employeeId())) {
                throw new ForbiddenException("employeeId is not you");
            }
        } else if (!managerOrHr) {
            throw new ForbiddenException("You can only create approvals for your own requests");
        }
        EmployeeDto employee = employees.employee(r.employeeId())
                .orElseThrow(() -> new NotFoundException("Employee " + r.employeeId() + " not found"));
        List<Approver> line = lines.line(r.employeeId(), type.getCode()).approvers().stream()
                .filter(a -> !Objects.equals(a.id(), r.employeeId()))
                .limit(r.levels())
                .map(a -> new Approver(a.id(), a.fullName(), a.email()))
                .toList();
        Approval a = new Approval();
        a.setRequestType(type.getCode());
        a.setReferenceId(r.referenceId());
        a.setEmployeeId(r.employeeId());
        a.setEmployeeKeycloakId(r.employeeKeycloakId());
        a.setEmployeeName(employee.fullName());
        a.setEmployeeEmail(employee.email());
        a.setSummary(r.summary());
        a.start(line, Boolean.TRUE.equals(r.hrRequired()));
        a = repository.save(a);
        ApprovalResponse response = ApprovalResponse.from(a);
        events.changed(new ApprovalChangedEvent(response, "CREATED", caller.getClaimAsString("preferred_username"), null));
        return response;
    }

    // ---------- read ----------

    @Transactional(readOnly = true)
    public ApprovalResponse get(Long id, Jwt caller, boolean isHr) {
        return ApprovalResponse.from(visible(getOrThrow(id), caller, isHr));
    }

    @Transactional(readOnly = true)
    public ApprovalResponse byReference(String type, Long referenceId, Jwt caller, boolean isHr) {
        Approval a = repository.findByRequestTypeAndReferenceId(type.toUpperCase(Locale.ROOT), referenceId)
                .orElseThrow(() -> new NotFoundException("No approval for " + type + " " + referenceId));
        return ApprovalResponse.from(visible(a, caller, isHr));
    }

    @Transactional(readOnly = true)
    public List<ApprovalResponse> inbox() {
        EmployeeDto me = employees.me();
        return repository.findByCurrentApproverIdAndStatusOrderByCreatedAt(me.id(), ApprovalStatus.PENDING).stream()
                .map(ApprovalResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<ApprovalResponse> hrQueue(boolean allPending) {
        return (allPending
                ? repository.findByStatusOrderByCreatedAt(ApprovalStatus.PENDING)
                : repository.findByAwaitingHrTrueAndStatusOrderByCreatedAt(ApprovalStatus.PENDING))
                .stream().map(ApprovalResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<ApprovalResponse> mine(Jwt caller) {
        return repository.findByEmployeeKeycloakIdOrderByCreatedAtDesc(caller.getSubject()).stream()
                .map(ApprovalResponse::from).toList();
    }

    private Approval visible(Approval a, Jwt caller, boolean isHr) {
        if (isHr || a.getEmployeeKeycloakId().equals(caller.getSubject())) {
            return a;
        }
        if (a.approverIds().contains(employees.me().id())) {
            return a;
        }
        throw new ForbiddenException("You can't see this approval");
    }

    // ---------- decide ----------

    @Transactional
    public ApprovalResponse decide(Long id, Jwt caller, boolean isHr, ApprovalStatus decision, String note) {
        Approval a = getOrThrow(id);
        if (!a.isPending()) {
            throw new ConflictException("This request is already " + a.getStatus());
        }
        if (a.getEmployeeKeycloakId().equals(caller.getSubject())) {
            throw new ForbiddenException("You can't approve or reject your own request");
        }
        EmployeeDto me = employees.me();
        String username = caller.getClaimAsString("preferred_username");
        ApprovalSettings rules = settings.get();
        RequestType type = settings.type(a.getRequestType());
        String action;
        if (Objects.equals(a.getCurrentApproverId(), me.id())) {
            int level = a.getCurrentLevel();
            if (decision == ApprovalStatus.APPROVED) {
                if (a.isFinalStep()) {
                    sourceCheck.requireApprovable(type, a);
                }
                a.approveCurrentLevel(me.id(), username, note);
                action = "APPROVED_LEVEL_" + level;
            } else {
                a.rejectAtCurrentLevel(me.id(), username, note);
                action = "REJECTED_LEVEL_" + level;
            }
        } else if (isHr && (a.isAwaitingHr() || rules.isHrCanDecideAnyStage())) {
            if (decision == ApprovalStatus.APPROVED) {
                sourceCheck.requireApprovable(type, a);
            }
            a.decideByHr(decision, me.id(), username, note);
            action = decision.name() + "_BY_HR";
        } else if (isHr) {
            throw new ForbiddenException("HR decides once the managers are done (this request is " + a.getStage() + ")");
        } else {
            throw new ForbiddenException(a.approverIds().contains(me.id())
                    ? "Not your turn yet: this request is " + a.getStage()
                    : "Only the managers in this request's approval line (or HR) can decide it");
        }
        ApprovalResponse response = ApprovalResponse.from(a);
        events.changed(new ApprovalChangedEvent(response, action, username, note));
        return response;
    }

    // The employee withdraws (the owning service calls this when its request is cancelled)
    @Transactional
    public ApprovalResponse cancel(Long id, Jwt caller) {
        Approval a = getOrThrow(id);
        if (!a.getEmployeeKeycloakId().equals(caller.getSubject())) {
            throw new ForbiddenException("Only the employee who asked can cancel it");
        }
        if (!a.isPending()) {
            throw new ConflictException("This request is already " + a.getStatus());
        }
        a.cancel();
        ApprovalResponse response = ApprovalResponse.from(a);
        events.changed(new ApprovalChangedEvent(response, "CANCELLED", caller.getClaimAsString("preferred_username"), null));
        return response;
    }

    private Approval getOrThrow(Long id) {
        return repository.findById(id).orElseThrow(() -> new NotFoundException("Approval " + id + " not found"));
    }
}
