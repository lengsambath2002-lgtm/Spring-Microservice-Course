package com.lsb.portal.overtime.dto;

// POST /api/approvals on approval-service. levels / hrRequired come from the overtime policy (HR edits it).
public record CreateApprovalRequest(String requestType, Long referenceId, Long employeeId, String employeeKeycloakId,
                                    Integer levels, Boolean hrRequired, String summary) {
}
