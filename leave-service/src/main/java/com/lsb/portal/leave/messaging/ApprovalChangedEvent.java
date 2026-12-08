package com.lsb.portal.leave.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.lsb.portal.leave.dto.ApprovalSnapshot;

// Our copy of approval-service's event (type id "approvalChanged", routing key approval.leave)
@JsonIgnoreProperties(ignoreUnknown = true)
public record ApprovalChangedEvent(ApprovalSnapshot approval, String action, String actor, String note) {
}
