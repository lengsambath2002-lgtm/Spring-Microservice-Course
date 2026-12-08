package com.lsb.portal.approval.dto;

import com.lsb.portal.approval.entity.Approval;
import com.lsb.portal.approval.entity.ApprovalStatus;
import com.lsb.portal.approval.entity.Approver;
import com.lsb.portal.approval.entity.Decision;

import java.time.Instant;
import java.util.List;

// Also the body of the RabbitMQ event: the owning services copy it onto their request
public record ApprovalResponse(Long id, String requestType, Long referenceId, Long employeeId, String employeeName,
                               String employeeEmail,
                               String summary, ApprovalStatus status, String stage, List<Long> approverIds,
                               List<Approver> approvers, int currentLevel, Long currentApproverId,
                               String currentApproverName, String currentApproverEmail, boolean hrRequired,
                               boolean awaitingHr, List<Decision> decisions, Instant createdAt, Instant decidedAt) {

    public static ApprovalResponse from(Approval a) {
        Approver current = a.currentApprover();
        return new ApprovalResponse(a.getId(), a.getRequestType(), a.getReferenceId(), a.getEmployeeId(),
                a.getEmployeeName(), a.getEmployeeEmail(), a.getSummary(), a.getStatus(), a.getStage(), a.approverIds(),
                List.copyOf(a.getApprovers()), a.getCurrentLevel(), a.getCurrentApproverId(),
                current == null ? null : current.fullName(), current == null ? null : current.email(),
                a.isHrRequired(), a.isAwaitingHr(), List.copyOf(a.getDecisions()), a.getCreatedAt(), a.getDecidedAt());
    }
}
