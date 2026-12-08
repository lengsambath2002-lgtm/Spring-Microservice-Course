package com.lsb.portal.notification.service;

import com.lsb.portal.notification.repository.NotificationReadRepository;
import com.lsb.portal.notification.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

// Every night: delete notifications older than HR's "keep days"
@Slf4j
@Component
@RequiredArgsConstructor
public class Cleanup {

    private final NotificationRepository notifications;
    private final NotificationReadRepository reads;
    private final SettingsService settings;
    private final Clock clock;

    @Scheduled(cron = "0 30 2 * * *")
    @Transactional
    public void run() {
        Instant before = Instant.now(clock).minus(Duration.ofDays(settings.current().getKeepDays()));
        int deleted = notifications.deleteOlderThan(before);
        int orphans = reads.deleteOrphans();
        if (deleted > 0) {
            log.info("Deleted {} notifications older than {} ({} read marks)", deleted, before, orphans);
        }
    }
}
