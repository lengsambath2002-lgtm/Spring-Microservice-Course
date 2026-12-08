package com.lsb.portal.notification;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.web.config.EnableSpringDataWebSupport;
import org.springframework.scheduling.annotation.EnableScheduling;

import static org.springframework.data.web.config.EnableSpringDataWebSupport.PageSerializationMode.VIA_DTO;

// Notifications of the portal (ported from bizweb HRMS: user notifications, web push, e-mails).
//   in:  RabbitMQ "approval.*"            ← approval-service (every request type: leave, overtime, ...)
//        Kafka "company.announcements"    ← announcement-service
//   out: the in-app inbox (REST), e-mail (SMTP) and browser web push (VAPID)
// What is sent, to which channel and with which text is data HR edits: /api/notifications/settings, /types.
@SpringBootApplication
@EnableScheduling
@EnableSpringDataWebSupport(pageSerializationMode = VIA_DTO)
public class NotificationServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(NotificationServiceApplication.class, args);
    }
}
