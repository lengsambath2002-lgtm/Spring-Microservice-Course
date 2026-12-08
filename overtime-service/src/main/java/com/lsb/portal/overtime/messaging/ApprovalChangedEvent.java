package com.lsb.portal.overtime.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.lsb.portal.overtime.dto.ApprovalSnapshot;

// Our copy of approval-service's event (type id "approvalChanged", routing key approval.overtime)
@JsonIgnoreProperties(ignoreUnknown = true)
public record ApprovalChangedEvent(ApprovalSnapshot approval, String action, String actor, String note) {
}
