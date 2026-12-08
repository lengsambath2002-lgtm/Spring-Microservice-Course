package com.lsb.portal.notification.service;

import com.lsb.portal.notification.config.NotificationSeeder;
import com.lsb.portal.notification.entity.Notification;
import com.lsb.portal.notification.entity.NotificationType;
import com.lsb.portal.notification.messaging.AnnouncementPublishedEvent;
import com.lsb.portal.notification.messaging.ApprovalChangedEvent;
import com.lsb.portal.notification.repository.NotificationRepository;
import com.lsb.portal.notification.repository.NotificationTypeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

// Turns events into notifications (bizweb: the receiver list of each leave/overtime request):
//   - a request waits for someone       → that approver           APPROVAL_REQUESTED
//   - a request waits for HR             → everyone with HR_ADMIN  APPROVAL_HR
//   - a request is approved or rejected  → the requester           APPROVAL_DECIDED
//   - a request is cancelled             → the approver it waited for  APPROVAL_CANCELLED
//   - an announcement                    → everyone, or one department  ANNOUNCEMENT
// Whether each is sent, on which channel and with which words: the NotificationType rows (HR).
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    public static final String ALL = "ALL";
    public static final String ROLE = "ROLE:";
    public static final String DEPT = "DEPT:";

    private final NotificationRepository notifications;
    private final NotificationTypeRepository types;
    private final Delivery delivery;
    private final Clock clock;

    // Nobody in the line, a level out of range, or the current level already approved: HR had it
    static boolean wasWaitingForHr(ApprovalChangedEvent.Approval a) {
        int level = a.currentLevel();
        if (a.approvers().isEmpty() || level < 1 || level > a.approvers().size()) {
            return true;
        }
        return a.decisions().stream().anyMatch(d -> d.level() == level && "APPROVED".equals(d.decision()));
    }

    public void onApproval(ApprovalChangedEvent event) {
        ApprovalChangedEvent.Approval a = event.approval();
        if (a == null || event.action() == null) {
            return;
        }
        Map<String, String> v = new HashMap<>();
        v.put("employee", a.employeeName() == null ? "Someone" : a.employeeName());
        v.put("type", a.requestType() == null ? "" : a.requestType().toLowerCase(Locale.ROOT).replace('_', ' '));
        v.put("summary", a.summary());
        v.put("level", String.valueOf(a.currentLevel()));
        v.put("approver", a.currentApproverName());
        v.put("actor", event.actor());
        v.put("note", event.note() == null || event.note().isBlank() ? null
                : "Note from " + (event.actor() == null ? "the approver" : event.actor()) + ": " + event.note());
        String key = "approval:" + a.id() + ":" + event.action();

        if ("CANCELLED".equals(event.action())) {
            // A cancelled approval has no current approver any more: work out who it was waiting for
            if (wasWaitingForHr(a)) {
                toAudience(NotificationSeeder.APPROVAL_CANCELLED, ROLE + "HR_ADMIN", v, key);
            } else {
                ApprovalChangedEvent.Approver waited = a.approvers().get(a.currentLevel() - 1);
                v.put("approver", waited.fullName());
                toPerson(NotificationSeeder.APPROVAL_CANCELLED, waited.email(), v, key);
            }
        } else if ("PENDING".equals(a.status())) {
            if (a.awaitingHr()) {
                toAudience(NotificationSeeder.APPROVAL_HR, ROLE + "HR_ADMIN", v, key);
            } else {
                toPerson(NotificationSeeder.APPROVAL_REQUESTED, a.currentApproverEmail(), v, key);
            }
        } else if ("APPROVED".equals(a.status()) || "REJECTED".equals(a.status())) {
            v.put("decision", a.status().toLowerCase(Locale.ROOT));
            toPerson(NotificationSeeder.APPROVAL_DECIDED, a.employeeEmail(), v, key);
        }
    }

    public void onAnnouncement(AnnouncementPublishedEvent e) {
        if (e == null) {
            return;
        }
        String audience = e.audience() == null || e.audience().isBlank() || ALL.equals(e.audience())
                ? ALL : DEPT + e.audience();
        Map<String, String> v = new HashMap<>();
        v.put("title", e.title());
        v.put("body", e.body());
        v.put("author", e.author());
        toAudience(NotificationSeeder.ANNOUNCEMENT, audience, v, "announcement:" + e.id());
    }

    public Optional<Notification> toPerson(String type, String email, Map<String, String> values, String dedupeKey) {
        if (email == null || email.isBlank()) {
            log.info("No e-mail for a {} notification ({}): skipped", type, dedupeKey);
            return Optional.empty();
        }
        String to = email.toLowerCase(Locale.ROOT);
        return create(type, to, null, values, dedupeKey == null ? null : dedupeKey + ":" + to);
    }

    public Optional<Notification> toAudience(String type, String audience, Map<String, String> values, String dedupeKey) {
        return create(type, null, audience, values, dedupeKey);
    }

    private Optional<Notification> create(String typeCode, String email, String audience, Map<String, String> values,
                                          String dedupeKey) {
        Optional<NotificationType> type = types.findById(typeCode).filter(NotificationType::isActive);
        if (type.isEmpty()) {
            log.info("Notification type {} is switched off: nothing sent", typeCode);
            return Optional.empty();
        }
        if (dedupeKey != null && notifications.existsByDedupeKey(dedupeKey)) {
            log.info("Already notified ({}), redelivered event ignored", dedupeKey);
            return Optional.empty();
        }
        NotificationType t = type.get();
        Notification n = new Notification();
        n.setType(t.getCode());
        n.setRecipientEmail(email);
        n.setAudience(audience);
        n.setTitle(Templates.truncate(Templates.render(t.getTitleTemplate(), values), 200));
        n.setBody(Templates.truncate(Templates.render(t.getBodyTemplate(), values), 2000));
        n.setLink(t.getLink());
        n.setDedupeKey(dedupeKey);
        n.setCreatedAt(Instant.now(clock));
        try {
            n = notifications.save(n);
        } catch (DataIntegrityViolationException ex) {
            return Optional.empty();       // the same event, saved meanwhile by another consumer
        }
        log.info("🔔 {} → {}: {}", t.getCode(), email != null ? email : audience, n.getTitle());
        delivery.deliver(n, t);
        return Optional.of(n);
    }
}
