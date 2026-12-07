package com.lsb.portal.notification.messaging;

import java.time.Instant;

// Copy of announcement-service's event. Arrives via Kafka topic "company.announcements".
public record AnnouncementPublishedEvent(String id, String title, String body,
                                         String audience, String author, Instant publishedAt) {
}
