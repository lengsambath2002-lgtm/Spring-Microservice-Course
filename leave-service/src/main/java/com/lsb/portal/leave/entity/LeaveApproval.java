package com.lsb.portal.leave.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import java.time.Instant;

// One decision on a leave request: by a manager at level 1, 2, ... or by HR (level 0).
@Embeddable
public record LeaveApproval(
        int level,
        Long approverId,
        @Column(length = 100) String approverUsername,
        @Enumerated(EnumType.STRING) @Column(length = 20) LeaveStatus decision,
        @Column(length = 500) String note,
        Instant decidedAt
) {
    public static final int HR_LEVEL = 0;
}
