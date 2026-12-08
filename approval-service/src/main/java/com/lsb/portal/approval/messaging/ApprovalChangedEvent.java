package com.lsb.portal.approval.messaging;

import com.lsb.portal.approval.dto.ApprovalResponse;

// Published on every change. action: CREATED, APPROVED_LEVEL_n, REJECTED_LEVEL_n, APPROVED_BY_HR,
// REJECTED_BY_HR, CANCELLED. Routing key "approval.<type in lower case>", e.g. approval.leave.
public record ApprovalChangedEvent(ApprovalResponse approval, String action, String actor, String note) {
}
