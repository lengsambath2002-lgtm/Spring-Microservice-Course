package com.lsb.portal.notification.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

// "This person has read this broadcast" (personal notifications use Notification.readAt)
@Entity
@Table(name = "notification_read", uniqueConstraints = @UniqueConstraint(columnNames = {"notification_id", "reader_email"}))
@Getter
@NoArgsConstructor
public class NotificationRead {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "notification_id", nullable = false)
    private Long notificationId;

    @Column(name = "reader_email", nullable = false, length = 100)
    private String readerEmail;

    private Instant readAt;

    public NotificationRead(Long notificationId, String readerEmail, Instant readAt) {
        this.notificationId = notificationId;
        this.readerEmail = readerEmail;
        this.readAt = readAt;
    }
}
