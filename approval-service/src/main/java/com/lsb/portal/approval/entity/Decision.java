package com.lsb.portal.approval.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import java.time.Instant;

// One decision. level 0 = HR.
@Embeddable
public record Decision(
        @Column(name = "decision_level") int level,
        Long approverId,
        String approverUsername,
        @Enumerated(EnumType.STRING) ApprovalStatus decision,
        String note,
        Instant decidedAt
) {
    public static final int HR_LEVEL = 0;
}
