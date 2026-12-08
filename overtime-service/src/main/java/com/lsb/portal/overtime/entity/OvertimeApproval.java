package com.lsb.portal.overtime.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import java.time.Instant;

// One decision in the approval line. level 0 = HR.
@Embeddable
public record OvertimeApproval(
        @Column(name = "approval_level") int level,
        Long approverId,
        String approverUsername,
        @Enumerated(EnumType.STRING) OvertimeStatus decision,
        String note,
        Instant decidedAt
) {
    public static final int HR_LEVEL = 0;
}
