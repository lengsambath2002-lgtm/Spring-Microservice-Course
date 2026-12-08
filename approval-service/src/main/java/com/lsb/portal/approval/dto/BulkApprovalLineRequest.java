package com.lsb.portal.approval.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

// PUT /api/approvals/lines: the same line for several employees (requestType null = ALL)
public record BulkApprovalLineRequest(@NotEmpty List<Long> employeeIds, String requestType,
                                      @NotNull List<ApprovalLineRequest.@Valid Step> approvers) {
}
