package com.lsb.portal.notification.repository;

import com.lsb.portal.notification.entity.Notification;
import com.lsb.portal.notification.entity.NotificationRead;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class InboxQueriesTest {

    @Autowired
    NotificationRepository notifications;
    @Autowired
    NotificationReadRepository reads;

    static final List<String> ALICE = List.of("ALL", "ROLE:EMPLOYEE", "DEPT:IT");
    static final List<String> HANA = List.of("ALL", "ROLE:EMPLOYEE", "ROLE:HR_ADMIN", "DEPT:HR");

    Notification add(String email, String audience, String title, int minute) {
        Notification n = new Notification();
        n.setType("T");
        n.setRecipientEmail(email);
        n.setAudience(audience);
        n.setTitle(title);
        n.setCreatedAt(Instant.parse("2027-01-04T09:00:00Z").plusSeconds(60L * minute));
        return notifications.save(n);
    }

    @Test
    void everyoneSeesTheirOwnAndTheirAudiences() {
        add("alice@lsb.com", null, "for alice", 1);
        add("bob@lsb.com", null, "for bob", 2);
        Notification all = add(null, "ALL", "for everyone", 3);
        add(null, "ROLE:HR_ADMIN", "for HR", 4);
        add(null, "DEPT:IT", "for IT", 5);

        var page = PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "createdAt"));
        assertThat(notifications.inbox("alice@lsb.com", ALICE, false, page).map(Notification::getTitle))
                .containsExactly("for IT", "for everyone", "for alice");
        assertThat(notifications.inbox("hana@lsb.com", HANA, false, page).map(Notification::getTitle))
                .containsExactly("for HR", "for everyone");

        assertThat(notifications.unreadCount("alice@lsb.com", ALICE)).isEqualTo(3);
        reads.save(new NotificationRead(all.getId(), "alice@lsb.com", Instant.now()));
        assertThat(notifications.unreadCount("alice@lsb.com", ALICE)).isEqualTo(2);
        assertThat(notifications.unreadCount("hana@lsb.com", HANA)).isEqualTo(2);     // alice's read mark is hers only
        assertThat(notifications.inbox("alice@lsb.com", ALICE, true, page).map(Notification::getTitle))
                .containsExactly("for IT", "for alice");
    }

    @Test
    void readAllMarksPersonalAndBroadcasts() {
        add("alice@lsb.com", null, "for alice", 1);
        add(null, "ALL", "for everyone", 2);
        assertThat(notifications.markPersonalRead("alice@lsb.com", Instant.now())).isEqualTo(1);
        List<Long> unread = notifications.unreadBroadcastIds("alice@lsb.com", ALICE);
        assertThat(unread).hasSize(1);
        reads.saveAll(unread.stream().map(id -> new NotificationRead(id, "alice@lsb.com", Instant.now())).toList());
        assertThat(notifications.unreadCount("alice@lsb.com", ALICE)).isZero();
    }

    @Test
    void oldOnesAreDeleted() {
        add("alice@lsb.com", null, "old", -60 * 24 * 400);
        add("alice@lsb.com", null, "new", 1);
        assertThat(notifications.deleteOlderThan(Instant.parse("2026-01-01T00:00:00Z"))).isEqualTo(1);
        assertThat(notifications.findAll()).extracting(Notification::getTitle).containsExactly("new");
    }
}
