package com.lsb.portal.approval.entity;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// The workflow of one approval, without Spring
class ApprovalFlowTest {

    static final Approver BOB = new Approver(2L, "Bob", "bob@lsb.com");
    static final Approver HANA = new Approver(1L, "Hana", "hana@lsb.com");

    @Test
    void twoLevels_inOrder_thenApproved() {
        Approval a = new Approval();
        a.start(List.of(BOB, HANA), false);
        assertThat(a.getStage()).isEqualTo("WAITING_MANAGER_LEVEL_1");
        assertThat(a.currentApprover()).isEqualTo(BOB);
        assertThat(a.isFinalStep()).isFalse();

        a.approveCurrentLevel(2L, "bob", null);
        assertThat(a.getCurrentApproverId()).isEqualTo(1L);
        assertThat(a.isFinalStep()).isTrue();

        a.approveCurrentLevel(1L, "hana", "ok");
        assertThat(a.getStatus()).isEqualTo(ApprovalStatus.APPROVED);
        assertThat(a.getDecisions()).extracting(Decision::level).containsExactly(1, 2);
        assertThat(a.getDecidedAt()).isNotNull();
        assertThat(a.getCurrentApproverId()).isNull();
    }

    @Test
    void hrStep_afterTheManagers() {
        Approval a = new Approval();
        a.start(List.of(BOB), true);
        assertThat(a.isFinalStep()).isFalse();
        a.approveCurrentLevel(2L, "bob", null);
        assertThat(a.getStage()).isEqualTo("WAITING_HR");
        assertThat(a.isAwaitingHr()).isTrue();
        a.decideByHr(ApprovalStatus.APPROVED, 1L, "hana", null);
        assertThat(a.getStatus()).isEqualTo(ApprovalStatus.APPROVED);
        assertThat(a.getDecisions().getLast().level()).isEqualTo(Decision.HR_LEVEL);
    }

    @Test
    void emptyLine_goesToHr_andOneRejectionEndsIt() {
        Approval a = new Approval();
        a.start(List.of(), false);
        assertThat(a.getStage()).isEqualTo("WAITING_HR");

        Approval b = new Approval();
        b.start(List.of(BOB, HANA), false);
        b.rejectAtCurrentLevel(2L, "bob", "no");
        assertThat(b.getStatus()).isEqualTo(ApprovalStatus.REJECTED);
        assertThat(b.getCurrentApproverId()).isNull();
        assertThat(b.approverIds()).containsExactly(2L, 1L);
    }

    @Test
    void cancel() {
        Approval a = new Approval();
        a.start(List.of(BOB), false);
        a.cancel();
        assertThat(a.getStatus()).isEqualTo(ApprovalStatus.CANCELLED);
        assertThat(a.isPending()).isFalse();
    }
}
