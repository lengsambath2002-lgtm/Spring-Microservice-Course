package com.lsb.portal.notification.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

// One notification. Either for one person (recipientEmail) or for an audience:
//   "ALL", "ROLE:HR_ADMIN", "DEPT:<department code>" (read state of those: NotificationRead).
@Entity
@Table(name = "notification", indexes = {
        @Index(name = "ix_notification_recipient", columnList = "recipient_email"),
        @Index(name = "ix_notification_audience", columnList = "audience")})
@Getter
@Setter
@NoArgsConstructor
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 40)
    private String type;

    @Column(name = "recipient_email", length = 100)
    private String recipientEmail;

    @Column(length = 60)
    private String audience;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(length = 2000)
    private String body;

    @Column(length = 300)
    private String link;

    // The same event delivered twice (RabbitMQ redelivery) must not notify twice
    @Column(name = "dedupe_key", unique = true, length = 200)
    private String dedupeKey;

    @Column(nullable = false)
    private Instant createdAt;

    private Instant readAt;

    public boolean isBroadcast() {
        return recipientEmail == null;
    }
}
