package com.lsb.portal.notification.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

// A browser that accepted push notifications (bizweb WebPushSubscription). Roles and department are
// remembered at subscription time so broadcasts can reach it.
@Entity
@Table(name = "push_subscription")
@Getter
@Setter
@NoArgsConstructor
public class PushSubscription {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 1000)
    private String endpoint;

    @Column(nullable = false, length = 200)
    private String p256dh;

    @Column(nullable = false, length = 100)
    private String auth;

    @Column(nullable = false, length = 100)
    private String email;

    @Column(length = 200)
    private String roles;            // ",EMPLOYEE,HR_ADMIN,"

    @Column(length = 20)
    private String departmentCode;

    private Instant createdAt;

    private Instant lastSentAt;
}
