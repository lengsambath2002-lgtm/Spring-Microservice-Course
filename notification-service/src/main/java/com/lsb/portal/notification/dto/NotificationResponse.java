package com.lsb.portal.notification.dto;

import com.lsb.portal.notification.entity.Notification;

import java.time.Instant;

public record NotificationResponse(Long id, String type, String title, String body, String link,
                                   Instant createdAt, boolean read, boolean broadcast) {

    public static NotificationResponse of(Notification n, boolean read) {
        return new NotificationResponse(n.getId(), n.getType(), n.getTitle(), n.getBody(), n.getLink(),
                n.getCreatedAt(), read, n.isBroadcast());
    }
}
