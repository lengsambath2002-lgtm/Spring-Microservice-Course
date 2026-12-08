package com.lsb.portal.approval.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.List;

// PUT /api/approvals/lines/{employeeId}?type=LEAVE. Empty list = remove it (back to the fallback).
public record ApprovalLineRequest(@NotNull List<@Valid Step> approvers) {

    public record Step(@Positive int level, @NotNull Long approverId) {
    }
}
