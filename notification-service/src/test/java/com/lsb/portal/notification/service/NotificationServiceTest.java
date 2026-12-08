package com.lsb.portal.notification.service;

import com.lsb.portal.notification.config.NotificationSeeder;
import com.lsb.portal.notification.entity.Notification;
import com.lsb.portal.notification.entity.NotificationType;
import com.lsb.portal.notification.messaging.AnnouncementPublishedEvent;
import com.lsb.portal.notification.messaging.ApprovalChangedEvent;
import com.lsb.portal.notification.repository.NotificationRepository;
import com.lsb.portal.notification.repository.NotificationTypeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NotificationServiceTest {

    NotificationRepository repo = mock(NotificationRepository.class);
    NotificationTypeRepository types = mock(NotificationTypeRepository.class);
    Delivery delivery = mock(Delivery.class);
    NotificationService service;
    Map<String, NotificationType> seeded;

    @BeforeEach
    void setUp() {
        seeded = NotificationSeeder.defaults().stream().collect(Collectors.toMap(NotificationType::getCode, Function.identity()));
        when(types.findById(anyString())).thenAnswer(i -> Optional.ofNullable(seeded.get(i.<String>getArgument(0))));
        when(repo.save(any())).thenAnswer(i -> {
            Notification n = i.getArgument(0);
            n.setId(42L);
            return n;
        });
        service = new NotificationService(repo, types, delivery, Clock.fixed(Instant.parse("2027-01-04T09:00:00Z"), ZoneOffset.UTC));
    }

    static ApprovalChangedEvent event(String action, String status, boolean awaitingHr, String note) {
        return new ApprovalChangedEvent(new ApprovalChangedEvent.Approval(7L, "LEAVE", 70L, 3L, "Alice Smith",
                "Alice@LSB.com", "Annual leave 2027-09-01 → 2027-09-01", status, 1, 2L, "Bob Jones", "bob@lsb.com",
                awaitingHr, List.of(new ApprovalChangedEvent.Approver(2L, "Bob Jones", "bob@lsb.com")), List.of()),
                action, "bob", note);
    }

    // What approval-service sends on cancel: no current approver any more, the level it stopped at
    static ApprovalChangedEvent cancelled(List<ApprovalChangedEvent.Decision> decisions) {
        return new ApprovalChangedEvent(new ApprovalChangedEvent.Approval(7L, "LEAVE", 70L, 3L, "Alice Smith",
                "alice@lsb.com", "Annual leave", "CANCELLED", 1, null, null, null, false,
                List.of(new ApprovalChangedEvent.Approver(2L, "Bob Jones", "Bob@LSB.com")), decisions),
                "CANCELLED", "alice", null);
    }

    @Test
    void cancelWhileWaitingForAManager_tellsThatManager() {
        service.onApproval(cancelled(List.of()));
        Notification n = saved();
        assertThat(n.getType()).isEqualTo(NotificationSeeder.APPROVAL_CANCELLED);
        assertThat(n.getRecipientEmail()).isEqualTo("bob@lsb.com");
    }

    @Test
    void cancelWhileWaitingForHr_tellsHr() {
        service.onApproval(cancelled(List.of(new ApprovalChangedEvent.Decision(1, "APPROVED"))));
        Notification n = saved();
        assertThat(n.getRecipientEmail()).isNull();
        assertThat(n.getAudience()).isEqualTo("ROLE:HR_ADMIN");
    }

    Notification saved() {
        ArgumentCaptor<Notification> c = ArgumentCaptor.forClass(Notification.class);
        verify(repo).save(c.capture());
        return c.getValue();
    }

    @Test
    void aNewRequestGoesToTheCurrentApprover() {
        service.onApproval(event("CREATED", "PENDING", false, null));
        Notification n = saved();
        assertThat(n.getRecipientEmail()).isEqualTo("bob@lsb.com");
        assertThat(n.getType()).isEqualTo(NotificationSeeder.APPROVAL_REQUESTED);
        assertThat(n.getTitle()).isEqualTo("Alice Smith: leave request");
        assertThat(n.getBody()).isEqualTo("Annual leave 2027-09-01 → 2027-09-01 — waiting for your approval (level 1).");
        assertThat(n.getDedupeKey()).isEqualTo("approval:7:CREATED:bob@lsb.com");
        verify(delivery).deliver(n, seeded.get(NotificationSeeder.APPROVAL_REQUESTED));
    }

    @Test
    void waitingForHrGoesToTheHrRole() {
        service.onApproval(event("APPROVED_LEVEL_1", "PENDING", true, null));
        Notification n = saved();
        assertThat(n.getRecipientEmail()).isNull();
        assertThat(n.getAudience()).isEqualTo("ROLE:HR_ADMIN");
        assertThat(n.getTitle()).isEqualTo("Alice Smith: leave request needs HR");
    }

    @Test
    void theDecisionGoesToTheRequesterWithTheNote() {
        service.onApproval(event("REJECTED_LEVEL_1", "REJECTED", false, "busy week"));
        Notification n = saved();
        assertThat(n.getRecipientEmail()).isEqualTo("alice@lsb.com");
        assertThat(n.getTitle()).isEqualTo("Your leave request was rejected");
        assertThat(n.getBody()).isEqualTo("Annual leave 2027-09-01 → 2027-09-01. Note from bob: busy week");
    }

    @Test
    void aRedeliveredEventIsIgnored() {
        when(repo.existsByDedupeKey("approval:7:CREATED:bob@lsb.com")).thenReturn(true);
        service.onApproval(event("CREATED", "PENDING", false, null));
        verify(repo, never()).save(any());
    }

    @Test
    void aTypeHrSwitchedOffSendsNothing() {
        seeded.get(NotificationSeeder.APPROVAL_DECIDED).setActive(false);
        service.onApproval(event("APPROVED_BY_HR", "APPROVED", false, null));
        verify(repo, never()).save(any());
        verify(delivery, never()).deliver(any(), any());
    }

    @Test
    void hrChangesTheWords() {
        seeded.get(NotificationSeeder.APPROVAL_DECIDED).setTitleTemplate("{type} {decision} by {actor}");
        service.onApproval(event("APPROVED_LEVEL_1", "APPROVED", false, null));
        assertThat(saved().getTitle()).isEqualTo("leave approved by bob");
    }

    @Test
    void announcementsGoToTheirAudience() {
        service.onAnnouncement(new AnnouncementPublishedEvent("a1", "Party", "Friday 5pm", "IT", "hana", Instant.now()));
        Notification n = saved();
        assertThat(n.getAudience()).isEqualTo("DEPT:IT");
        assertThat(n.getTitle()).isEqualTo("Party");
        assertThat(n.getBody()).isEqualTo("Friday 5pm");
    }
}
