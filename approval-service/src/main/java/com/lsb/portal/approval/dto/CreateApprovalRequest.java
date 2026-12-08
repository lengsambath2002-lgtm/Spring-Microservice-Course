package com.lsb.portal.approval.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

// POST /api/approvals, called by the service that owns the request (with the user's token).
// levels / hrRequired are the owner's rules (e.g. the leave type's approval levels).
public record CreateApprovalRequest(
        @NotBlank String requestType,
        @NotNull Long referenceId,
        @NotNull Long employeeId,
        @NotBlank String employeeKeycloakId,
        @NotNull @PositiveOrZero @Max(10) Integer levels,
        Boolean hrRequired,
        @Size(max = 500) String summary
) {
}
