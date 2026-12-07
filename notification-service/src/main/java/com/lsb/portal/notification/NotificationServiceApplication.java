package com.lsb.portal.notification;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

// No REST API and no database: this service only LISTENS (topic 13: event-driven).
//   RabbitMQ queue  "notification.leave"      ← leave-service        (topic 14)
//   Kafka topic     "company.announcements"   ← announcement-service (topic 15)
@SpringBootApplication
public class NotificationServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(NotificationServiceApplication.class, args);
    }
}
