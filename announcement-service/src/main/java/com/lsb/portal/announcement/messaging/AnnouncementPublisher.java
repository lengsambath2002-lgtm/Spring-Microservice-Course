package com.lsb.portal.announcement.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

// Topic 15 (Kafka): append the event to the topic. Kafka KEEPS it (retention), so any consumer
// group, even one created next month, can read it — unlike a RabbitMQ queue, where a message
// is gone once it is consumed.
@Slf4j
@Component
@RequiredArgsConstructor
public class AnnouncementPublisher {

    private final KafkaTemplate<String, AnnouncementPublishedEvent> kafka;

    @Value("${portal.announcements.topic:company.announcements}")
    private String topic;

    public void publish(AnnouncementPublishedEvent event) {
        // key = audience → same audience, same partition → kept in order
        kafka.send(topic, event.audience(), event)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Announcement {} NOT published: {}", event.id(), ex.toString());
                    } else {
                        log.info("Announcement {} → {}-{}@{}", event.id(), topic,
                                result.getRecordMetadata().partition(), result.getRecordMetadata().offset());
                    }
                });
    }
}
