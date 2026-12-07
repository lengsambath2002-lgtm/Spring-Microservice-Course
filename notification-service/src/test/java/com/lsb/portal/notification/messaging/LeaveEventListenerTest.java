package com.lsb.portal.notification.messaging;

import com.lsb.portal.notification.service.NotificationService;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

// Topic 5: the listener is a plain class, so it can be tested without RabbitMQ.
// (The broker wiring itself is checked in the full Docker Compose run, README "Test the whole flow".)
class LeaveEventListenerTest {

    NotificationService notifications = new NotificationService();
    LeaveEventListener listener = new LeaveEventListener(notifications);

    @Test
    void leaveRequested_notifiesTheManager() {
        listener.onLeaveRequested(new LeaveRequestedEvent(5L, 2L, "Alice Smith", 1L, "bob@lsb.com",
                LocalDate.of(2027, 1, 10), LocalDate.of(2027, 1, 14), "VACATION"));

        assertThat(notifications.sent()).singleElement().asString()
                .contains("To bob@lsb.com")
                .contains("Alice Smith requested VACATION leave 2027-01-10 → 2027-01-14");
    }

    @Test
    void leaveRequested_withUnknownManager_stillNotifies() {
        listener.onLeaveRequested(new LeaveRequestedEvent(5L, null, "Alice Smith", null, null,
                LocalDate.of(2027, 1, 10), LocalDate.of(2027, 1, 14), "SICK"));

        assertThat(notifications.sent()).singleElement().asString().contains("unknown");
    }

    @Test
    void leaveDecided_notifiesTheEmployee() {
        listener.onLeaveDecided(new LeaveDecidedEvent(5L, 2L, "alice@lsb.com", "APPROVED", 1L, Instant.now()));

        assertThat(notifications.sent()).singleElement().asString()
                .contains("To alice@lsb.com")
                .contains("was APPROVED");
    }
}
