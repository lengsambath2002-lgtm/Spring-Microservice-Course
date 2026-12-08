package com.lsb.portal.leave.dto;

// POST /api/approvals on approval-service. levels / hrRequired come from the leave type (HR edits them).
public record CreateApprovalRequest(String requestType, Long referenceId, Long employeeId, String employeeKeycloakId,
                                    Integer levels, Boolean hrRequired, String summary) {
}
