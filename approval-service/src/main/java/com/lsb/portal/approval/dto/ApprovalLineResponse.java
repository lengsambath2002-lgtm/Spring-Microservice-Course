package com.lsb.portal.approval.dto;

import java.util.List;

// source: ASSIGNED_FOR_TYPE (HR set a line for this request type), ASSIGNED (HR's line for ALL types),
//         MANAGER_CHAIN (nothing set: manager, manager's manager, ...)
public record ApprovalLineResponse(Long employeeId, String requestType, Source source, List<Step> steps) {

    public enum Source { ASSIGNED_FOR_TYPE, ASSIGNED, MANAGER_CHAIN }

    public record Step(int level, EmployeeDto approver) {
    }

    public List<EmployeeDto> approvers() {
        return steps.stream().map(Step::approver).toList();
    }
}
