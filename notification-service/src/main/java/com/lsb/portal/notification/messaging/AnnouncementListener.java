package com.lsb.portal.notification.messaging;

import com.lsb.portal.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

// Topic 15 (Kafka): consumer group "notification-service" gets every announcement.
@Component
@RequiredArgsConstructor
public class AnnouncementListener {

    public static final String TOPIC = "company.announcements";

    private final NotificationService notifications;

    @KafkaListener(topics = TOPIC, groupId = "notification-service")
    public void onAnnouncement(ConsumerRecord<String, AnnouncementPublishedEvent> record) {
        notifications.onAnnouncement(record.value());
    }
}
