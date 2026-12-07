package com.lsb.portal.announcement.messaging;

import java.time.Instant;

// The Kafka record VALUE on topic "company.announcements" (JSON). Copied into notification-service.
public record AnnouncementPublishedEvent(String id, String title, String body,
                                         String audience, String author, Instant publishedAt) {
}
