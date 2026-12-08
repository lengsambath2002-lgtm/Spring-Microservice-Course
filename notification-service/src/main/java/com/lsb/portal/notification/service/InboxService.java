package com.lsb.portal.notification.service;

import com.lsb.portal.notification.dto.NotificationResponse;
import com.lsb.portal.notification.entity.Notification;
import com.lsb.portal.notification.entity.NotificationRead;
import com.lsb.portal.notification.exception.NotFoundException;
import com.lsb.portal.notification.repository.NotificationReadRepository;
import com.lsb.portal.notification.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// The in-app list (bizweb: getAllNotification, readNotification, readAllNotification)
@Service
@RequiredArgsConstructor
public class InboxService {

    private final NotificationRepository notifications;
    private final NotificationReadRepository reads;
    private final Clock clock;

    @Transactional(readOnly = true)
    public Page<NotificationResponse> mine(Me me, boolean unreadOnly, Pageable pageable) {
        Page<Notification> page = notifications.inbox(me.email(), me.audiences(), unreadOnly, pageable);
        List<Long> broadcastIds = page.stream().filter(Notification::isBroadcast).map(Notification::getId).toList();
        Set<Long> readBroadcasts = broadcastIds.isEmpty() ? Set.of() : new HashSet<>(reads.readIds(me.email(), broadcastIds));
        return page.map(n -> NotificationResponse.of(n, n.isBroadcast() ? readBroadcasts.contains(n.getId()) : n.getReadAt() != null));
    }

    @Transactional(readOnly = true)
    public long unreadCount(Me me) {
        return notifications.unreadCount(me.email(), me.audiences());
    }

    @Transactional
    public void read(Me me, long id) {
        Notification n = notifications.findById(id)
                .filter(x -> me.email().equals(x.getRecipientEmail()) || me.audiences().contains(x.getAudience()))
                .orElseThrow(() -> new NotFoundException("Notification " + id + " not found"));
        if (!n.isBroadcast()) {
            if (n.getReadAt() == null) {
                n.setReadAt(Instant.now(clock));
            }
        } else if (!reads.existsByNotificationIdAndReaderEmail(id, me.email())) {
            reads.save(new NotificationRead(id, me.email(), Instant.now(clock)));
        }
    }

    @Transactional
    public int readAll(Me me) {
        Instant now = Instant.now(clock);
        int count = notifications.markPersonalRead(me.email(), now);
        List<Long> unread = notifications.unreadBroadcastIds(me.email(), me.audiences());
        reads.saveAll(unread.stream().map(id -> new NotificationRead(id, me.email(), now)).toList());
        return count + unread.size();
    }
}
