package com.lsb.portal.notification.messaging;

import com.lsb.portal.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

// Topic 15 (Kafka): consumer group "notification-service".
// Every group gets EVERY announcement (pub/sub); inside one group the 3 partitions are shared
// between instances. A brand-new group starts from the beginning (auto-offset-reset: earliest),
// which is how you "replay" old announcements.
@Component
@RequiredArgsConstructor
public class AnnouncementListener {

    public static final String TOPIC = "company.announcements";

    private final NotificationService notifications;

    @KafkaListener(topics = TOPIC, groupId = "notification-service")
    public void onAnnouncement(ConsumerRecord<String, AnnouncementPublishedEvent> record) {
        AnnouncementPublishedEvent e = record.value();
        notifications.broadcast(e.audience(), "%s: %s (by %s, partition %d, offset %d)"
                .formatted(e.title(), e.body(), e.author(), record.partition(), record.offset()));
    }
}
