package com.lsb.portal.overtime.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;
import java.util.List;

// approval-service's view of one approval (its ApprovalResponse JSON, the part we need).
// Comes back from our calls and inside the approval.overtime events; OvertimeRequest.applyApproval copies it.
@JsonIgnoreProperties(ignoreUnknown = true)
public record ApprovalSnapshot(Long id, String requestType, Long referenceId, Long employeeId, String status,
                               String stage, List<Long> approverIds, int currentLevel, Long currentApproverId,
                               String currentApproverName, String currentApproverEmail, boolean hrRequired,
                               boolean awaitingHr, List<Decision> decisions, Instant decidedAt) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Decision(int level, Long approverId, String approverUsername, String decision, String note,
                           Instant decidedAt) {
    }

    public List<Long> approverIds() {
        return approverIds == null ? List.of() : approverIds;
    }

    public List<Decision> decisions() {
        return decisions == null ? List.of() : decisions;
    }
}
