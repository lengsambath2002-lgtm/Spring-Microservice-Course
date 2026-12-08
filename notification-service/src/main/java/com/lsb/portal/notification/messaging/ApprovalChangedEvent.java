package com.lsb.portal.notification.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

// Our copy of approval-service's event (only the fields we use). Routing key "approval.<type>".
// action: CREATED, APPROVED_LEVEL_n, REJECTED_LEVEL_n, APPROVED_BY_HR, REJECTED_BY_HR, CANCELLED
@JsonIgnoreProperties(ignoreUnknown = true)
public record ApprovalChangedEvent(Approval approval, String action, String actor, String note) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Approval(Long id, String requestType, Long referenceId, Long employeeId, String employeeName,
                           String employeeEmail, String summary, String status, int currentLevel,
                           Long currentApproverId, String currentApproverName, String currentApproverEmail,
                           boolean awaitingHr, List<Approver> approvers, List<Decision> decisions) {

        public Approval {
            approvers = approvers == null ? List.of() : approvers;
            decisions = decisions == null ? List.of() : decisions;
        }
    }

    // Level n is approvers.get(n - 1)
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Approver(Long id, String fullName, String email) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Decision(int level, String decision) {
    }
}
