package com.lsb.portal.notification.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

// The one row of global notification settings (id 1). HR edits it: PUT /api/notifications/settings
@Entity
@Table(name = "notification_settings")
@Getter
@Setter
@NoArgsConstructor
public class NotificationSettings {

    public static final long ID = 1L;

    @Id
    private Long id = ID;

    private boolean emailEnabled = true;

    private boolean pushEnabled = true;

    @Column(length = 200)
    private String emailFrom = "Company Portal <no-reply@company.local>";

    // Links in e-mails and push messages start with this (the web app)
    @Column(length = 200)
    private String appUrl = "http://localhost:3000";

    // VAPID "sub" claim: how push services can reach the sender
    @Column(length = 200)
    private String pushSubject = "mailto:hr@company.local";

    private int pushTtlSeconds = 86400;

    // Notifications older than this are deleted every night
    private int keepDays = 180;

    // Push services we may POST to. "fcm.googleapis.com" = that host, ".push.apple.com" = any host under it.
    // (The endpoint comes from the browser: without this list the server could be made to call any URL.)
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "notification_push_host", joinColumns = @JoinColumn(name = "settings_id"))
    @Column(name = "host", length = 200)
    private List<String> pushHostAllowList = new ArrayList<>(List.of(
            "fcm.googleapis.com", "updates.push.services.mozilla.com", ".notify.windows.com", ".push.apple.com"));

    // Only for local tests with a fake push service on http
    private boolean allowInsecurePushEndpoints = false;
}
