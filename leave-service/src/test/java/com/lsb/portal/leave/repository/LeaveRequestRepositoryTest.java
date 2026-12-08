package com.lsb.portal.leave.repository;

import com.lsb.portal.leave.ApprovalSnapshots;
import com.lsb.portal.leave.entity.LeaveRequest;
import com.lsb.portal.leave.entity.LeaveStatus;
import com.lsb.portal.leave.entity.Shift;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

// Existing request: Alice (employee 2), Mon 11 → Fri 15 January, approvers Bob (1) then Carol (3), PENDING
@DataJpaTest
class LeaveRequestRepositoryTest {

    static final LocalDate JAN_11 = LocalDate.of(2027, 1, 11);
    static final LocalDate JAN_15 = LocalDate.of(2027, 1, 15);

    @Autowired
    LeaveRequestRepository repository;

    @Autowired
    TestEntityManager em;

    LeaveRequest existing;

    @BeforeEach
    void setUp() {
        LeaveRequest l = new LeaveRequest("kc-alice", "ANNUAL_LEAVE", JAN_11, Shift.MORNING, JAN_15, Shift.AFTERNOON, "trip");
        l.setEmployeeId(2L);
        l.setDays(5.0);
        l.applyApproval(ApprovalSnapshots.pending(null, List.of(1L, 3L), 1, false, "bob@lsb.com"));
        existing = repository.save(l);
    }

    @Test
    void activeRequests_touchingTheDates_areFound() {
        assertThat(repository.findActiveTouching("kc-alice", JAN_11, JAN_15)).hasSize(1);
        assertThat(repository.findActiveTouching("kc-alice", JAN_15, JAN_15.plusDays(3))).hasSize(1);
        assertThat(repository.findActiveTouching("kc-alice", JAN_15.plusDays(1), JAN_15.plusDays(2))).isEmpty();
        assertThat(repository.findActiveTouching("kc-bob", JAN_11, JAN_15)).isEmpty();
    }

    @Test
    void rejected_or_cancelled_requests_freeTheDays() {
        existing.cancel();
        repository.flush();

        assertThat(repository.findActiveTouching("kc-alice", JAN_11, JAN_15)).isEmpty();
    }

    @Test
    void theCurrentApprover_seesTheRequest_andTheNextLevelAfterApproval() {
        assertThat(repository.findByCurrentApproverIdAndStatusOrderByStartDate(1L, LeaveStatus.PENDING)).hasSize(1);
        assertThat(repository.findByCurrentApproverIdAndStatusOrderByStartDate(3L, LeaveStatus.PENDING)).isEmpty();

        existing.applyApproval(ApprovalSnapshots.pending(existing.getId(), List.of(1L, 3L), 2, false, "carol@lsb.com",
                ApprovalSnapshots.decision(1, 1L, "bob", "APPROVED")));
        repository.flush();

        assertThat(repository.findByCurrentApproverIdAndStatusOrderByStartDate(1L, LeaveStatus.PENDING)).isEmpty();
        assertThat(repository.findByCurrentApproverIdAndStatusOrderByStartDate(3L, LeaveStatus.PENDING)).hasSize(1);
    }

    @Test
    void approvalLine_andDecisions_arePersisted() {
        existing.applyApproval(ApprovalSnapshots.pending(existing.getId(), List.of(1L, 3L), 2, false, "carol@lsb.com",
                ApprovalSnapshots.decision(1, 1L, "bob", "APPROVED")));
        repository.flush();
        em.clear();

        LeaveRequest reloaded = repository.findById(existing.getId()).orElseThrow();
        assertThat(reloaded.getApproverIds()).containsExactly(1L, 3L);
        assertThat(reloaded.getApprovals()).singleElement()
                .satisfies(a -> assertThat(a.approverUsername()).isEqualTo("bob"));
        assertThat(reloaded.getStage()).isEqualTo("WAITING_MANAGER_LEVEL_2");
    }

    @Test
    void forBalance_countsByStatusAndYear() {
        assertThat(repository.findForBalance(2L, "ANNUAL_LEAVE", Set.of(LeaveStatus.PENDING),
                LocalDate.of(2027, 1, 1), LocalDate.of(2027, 12, 31))).hasSize(1);
        assertThat(repository.findForBalance(2L, "ANNUAL_LEAVE", Set.of(LeaveStatus.APPROVED),
                LocalDate.of(2027, 1, 1), LocalDate.of(2027, 12, 31))).isEmpty();
        assertThat(repository.findForBalance(2L, "SICK_LEAVE", Set.of(LeaveStatus.PENDING),
                LocalDate.of(2027, 1, 1), LocalDate.of(2027, 12, 31))).isEmpty();
    }
}
