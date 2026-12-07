package com.lsb.portal.leave.repository;

import com.lsb.portal.leave.entity.LeaveRequest;
import com.lsb.portal.leave.entity.LeaveStatus;
import com.lsb.portal.leave.entity.LeaveType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

// Existing request: Alice, 10 → 14 January (PENDING)
@DataJpaTest
class LeaveRequestRepositoryTest {

    static final LocalDate JAN_10 = LocalDate.of(2027, 1, 10);
    static final LocalDate JAN_14 = LocalDate.of(2027, 1, 14);

    @Autowired
    LeaveRequestRepository repository;

    LeaveRequest existing;

    @BeforeEach
    void setUp() {
        existing = repository.save(new LeaveRequest("kc-alice", LeaveType.VACATION, JAN_10, JAN_14, "trip"));
    }

    @Test
    void overlapping_ranges_areFound() {
        assertThat(repository.existsOverlap("kc-alice", JAN_10, JAN_14)).isTrue();                     // same days
        assertThat(repository.existsOverlap("kc-alice", JAN_14, JAN_14.plusDays(3))).isTrue();         // touches the last day
        assertThat(repository.existsOverlap("kc-alice", JAN_10.minusDays(5), JAN_10)).isTrue();        // touches the first day
        assertThat(repository.existsOverlap("kc-alice", JAN_10.plusDays(1), JAN_14.minusDays(1))).isTrue(); // inside
    }

    @Test
    void separate_ranges_orOtherEmployees_areNotOverlaps() {
        assertThat(repository.existsOverlap("kc-alice", JAN_14.plusDays(1), JAN_14.plusDays(2))).isFalse();
        assertThat(repository.existsOverlap("kc-bob", JAN_10, JAN_14)).isFalse();
    }

    @Test
    void rejected_or_cancelled_requests_freeTheDays() {
        existing.setStatus(LeaveStatus.CANCELLED);
        repository.flush();

        assertThat(repository.existsOverlap("kc-alice", JAN_10, JAN_14)).isFalse();
    }

    @Test
    void team_pendingRequests() {
        existing.setManagerId(7L);
        repository.flush();

        assertThat(repository.findByManagerIdAndStatusOrderByStartDate(7L, LeaveStatus.PENDING)).hasSize(1);
        assertThat(repository.findByManagerIdAndStatusOrderByStartDate(8L, LeaveStatus.PENDING)).isEmpty();
    }
}
