package com.lsb.portal.notification.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// One kind of notification: whether it is sent at all, on which channels, and its text.
// Templates use {placeholders}, e.g. "{employee}: {type} request" (see Templates for the list).
@Entity
@Table(name = "notification_type")
@Getter
@Setter
@NoArgsConstructor
public class NotificationType {

    @Id
    @Column(length = 40)
    private String code;

    @Column(nullable = false, length = 100)
    private String name;

    private boolean active = true;

    private boolean email;

    private boolean push;

    @Column(nullable = false, length = 200)
    private String titleTemplate;

    @Column(length = 1000)
    private String bodyTemplate;

    @Column(length = 300)
    private String link;

    public NotificationType(String code, String name, boolean email, boolean push, String titleTemplate,
                            String bodyTemplate, String link) {
        this.code = code;
        this.name = name;
        this.email = email;
        this.push = push;
        this.titleTemplate = titleTemplate;
        this.bodyTemplate = bodyTemplate;
        this.link = link;
    }
}
