package com.lsb.portal.leave;

import com.lsb.portal.leave.dto.ApprovalSnapshot;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

// Builds what approval-service answers / publishes, for tests.
public final class ApprovalSnapshots {

    public static final long APPROVAL_ID = 70L;

    private ApprovalSnapshots() {
    }

    public static ApprovalSnapshot.Decision decision(int level, Long approverId, String username, String decision) {
        return new ApprovalSnapshot.Decision(level, approverId, username, decision, null, Instant.parse("2027-01-02T09:00:00Z"));
    }

    // Waiting for the approver at `level` of `line` (level past the line + hrRequired = waiting for HR)
    public static ApprovalSnapshot pending(Long leaveId, List<Long> line, int level, boolean hrRequired,
                                           String currentEmail, ApprovalSnapshot.Decision... decisions) {
        boolean awaitingHr = level > line.size();
        Long current = awaitingHr ? null : line.get(level - 1);
        return new ApprovalSnapshot(APPROVAL_ID, "LEAVE", leaveId, 2L, "PENDING",
                awaitingHr ? "WAITING_HR" : "WAITING_MANAGER_LEVEL_" + level, line, level, current, null,
                currentEmail, hrRequired, awaitingHr, List.of(decisions), null);
    }

    public static ApprovalSnapshot decided(Long leaveId, List<Long> line, String status,
                                           ApprovalSnapshot.Decision... decisions) {
        return new ApprovalSnapshot(APPROVAL_ID, "LEAVE", leaveId, 2L, status, status, line, line.size(), null, null,
                null, false, false, new ArrayList<>(List.of(decisions)), Instant.parse("2027-01-02T09:00:00Z"));
    }
}
