package com.lsb.portal.overtime.service;

import com.lsb.portal.overtime.dto.ApprovalSnapshot;
import com.lsb.portal.overtime.entity.OvertimeApproval;
import com.lsb.portal.overtime.entity.OvertimeRequest;
import com.lsb.portal.overtime.entity.OvertimeStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// Copying approval-service's state onto one request, without Spring
class OvertimeRequestFlowTest {

    static ApprovalSnapshot.Decision d(int level, long by, String what) {
        return new ApprovalSnapshot.Decision(level, by, "u" + by, what, null, Instant.EPOCH);
    }

    static ApprovalSnapshot snap(String status, List<Long> line, int level, Long current, boolean hr,
                                 ApprovalSnapshot.Decision... decisions) {
        return new ApprovalSnapshot(70L, "OVERTIME", 1L, 3L, status, null, line, level, current, null, null, false, hr,
                List.of(decisions), null);
    }

    @Test
    void levelsAreCopied_thenApproved() {
        OvertimeRequest r = new OvertimeRequest();
        assertThat(r.applyApproval(snap("PENDING", List.of(10L, 20L), 1, 10L, false))).isTrue();
        assertThat(r.getStage()).isEqualTo("WAITING_MANAGER_LEVEL_1");
        assertThat(r.applyApproval(snap("PENDING", List.of(10L, 20L), 2, 20L, false, d(1, 10, "APPROVED")))).isTrue();
        assertThat(r.getCurrentApproverId()).isEqualTo(20L);
        assertThat(r.applyApproval(snap("APPROVED", List.of(10L, 20L), 2, null, false,
                d(1, 10, "APPROVED"), d(2, 20, "APPROVED")))).isTrue();
        assertThat(r.getStatus()).isEqualTo(OvertimeStatus.APPROVED);
        assertThat(r.getApprovals()).extracting(OvertimeApproval::level).containsExactly(1, 2);
        assertThat(r.getDecidedAt()).isNotNull();
    }

    @Test
    void sameOrOlderSnapshot_changesNothing() {
        OvertimeRequest r = new OvertimeRequest();
        r.applyApproval(snap("PENDING", List.of(10L), 1, null, true, d(1, 10, "APPROVED")));
        assertThat(r.getStage()).isEqualTo("WAITING_HR");
        assertThat(r.applyApproval(snap("PENDING", List.of(10L), 1, null, true, d(1, 10, "APPROVED")))).isFalse();
        assertThat(r.applyApproval(snap("PENDING", List.of(10L), 1, 10L, false))).isFalse();
        assertThat(r.getStage()).isEqualTo("WAITING_HR");
    }

    @Test
    void aDecidedOrCancelledRequest_isNotReopened() {
        OvertimeRequest r = new OvertimeRequest();
        r.applyApproval(snap("PENDING", List.of(10L), 1, 10L, false));
        r.cancel();
        assertThat(r.applyApproval(snap("APPROVED", List.of(10L), 1, null, false, d(1, 10, "APPROVED")))).isFalse();
        assertThat(r.getStatus()).isEqualTo(OvertimeStatus.CANCELLED);
    }

    @Test
    void minutesFollowTheTimes() {
        OvertimeRequest r = new OvertimeRequest();
        r.setTimes(LocalTime.of(17, 30), LocalTime.of(19, 45));
        assertThat(r.getMinutes()).isEqualTo(135);
    }
}
