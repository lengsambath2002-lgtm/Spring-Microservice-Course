package com.lsb.portal.leave.dto;

import com.lsb.portal.leave.entity.LeaveType;

public record LeaveTypeResponse(
        String code,
        String name,
        String description,
        double defaultDays,
        Double minDaysPerRequest,
        Double maxDaysPerRequest,
        int approvalLevels,
        boolean requiresHrApproval,
        boolean deductsBalance,
        boolean annualLeaveRules,
        boolean active
) {
    public static LeaveTypeResponse from(LeaveType t) {
        return new LeaveTypeResponse(t.getCode(), t.getName(), t.getDescription(), t.getDefaultDays(),
                t.getMinDaysPerRequest(), t.getMaxDaysPerRequest(), t.getApprovalLevels(),
                t.isRequiresHrApproval(), t.isDeductsBalance(), t.isAnnualLeaveRules(), t.isActive());
    }
}
