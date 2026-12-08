package com.lsb.portal.notification.config;

import com.lsb.portal.notification.entity.NotificationSettings;
import com.lsb.portal.notification.entity.NotificationType;
import com.lsb.portal.notification.repository.NotificationSettingsRepository;
import com.lsb.portal.notification.repository.NotificationTypeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

// Default settings and notification types (bizweb's notifications), written only when missing:
// whatever HR changed is never overwritten.
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationSeeder implements ApplicationRunner {

    public static final String APPROVAL_REQUESTED = "APPROVAL_REQUESTED";
    public static final String APPROVAL_HR = "APPROVAL_HR";
    public static final String APPROVAL_DECIDED = "APPROVAL_DECIDED";
    public static final String APPROVAL_CANCELLED = "APPROVAL_CANCELLED";
    public static final String ANNOUNCEMENT = "ANNOUNCEMENT";

    public static List<NotificationType> defaults() {
        return List.of(
                new NotificationType(APPROVAL_REQUESTED, "A request waits for my approval", true, true,
                        "{employee}: {type} request", "{summary} — waiting for your approval (level {level}).", "/approvals"),
                new NotificationType(APPROVAL_HR, "A request waits for HR", false, true,
                        "{employee}: {type} request needs HR", "{summary}", "/approvals"),
                new NotificationType(APPROVAL_DECIDED, "My request was decided", true, true,
                        "Your {type} request was {decision}", "{summary}. {note}", "/approvals"),
                new NotificationType(APPROVAL_CANCELLED, "A request I approve was cancelled", false, false,
                        "{employee} cancelled a {type} request", "{summary}", "/approvals"),
                new NotificationType(ANNOUNCEMENT, "Announcements", false, true,
                        "{title}", "{body}", "/announcements"));
    }

    private final NotificationSettingsRepository settings;
    private final NotificationTypeRepository types;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!settings.existsById(NotificationSettings.ID)) {
            settings.save(new NotificationSettings());
            log.info("Seeded the notification settings");
        }
        for (NotificationType t : defaults()) {
            if (!types.existsById(t.getCode())) {
                types.save(t);
                log.info("Seeded notification type {}", t.getCode());
            }
        }
    }
}
