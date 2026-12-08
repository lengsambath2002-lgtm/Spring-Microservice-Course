package com.lsb.portal.notification.service;

import com.lsb.portal.notification.dto.NotificationSettingsDto;
import com.lsb.portal.notification.dto.NotificationTypeRequest;
import com.lsb.portal.notification.entity.NotificationSettings;
import com.lsb.portal.notification.entity.NotificationType;
import com.lsb.portal.notification.exception.NotFoundException;
import com.lsb.portal.notification.repository.NotificationSettingsRepository;
import com.lsb.portal.notification.repository.NotificationTypeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

// HR edits what is sent and how (null in a request = keep the current value)
@Service
@RequiredArgsConstructor
public class SettingsService {

    private final NotificationSettingsRepository settings;
    private final NotificationTypeRepository types;

    @Transactional(readOnly = true)
    public NotificationSettings current() {
        return settings.findById(NotificationSettings.ID).orElseGet(NotificationSettings::new);
    }

    @Transactional
    public NotificationSettings update(NotificationSettingsDto d) {
        NotificationSettings s = settings.findById(NotificationSettings.ID).orElseGet(NotificationSettings::new);
        if (d.emailEnabled() != null) s.setEmailEnabled(d.emailEnabled());
        if (d.pushEnabled() != null) s.setPushEnabled(d.pushEnabled());
        if (d.emailFrom() != null) s.setEmailFrom(d.emailFrom().trim());
        if (d.appUrl() != null) s.setAppUrl(d.appUrl().trim().replaceAll("/+$", ""));
        if (d.pushSubject() != null) s.setPushSubject(d.pushSubject().trim());
        if (d.pushTtlSeconds() != null) s.setPushTtlSeconds(d.pushTtlSeconds());
        if (d.keepDays() != null) s.setKeepDays(d.keepDays());
        if (d.allowInsecurePushEndpoints() != null) s.setAllowInsecurePushEndpoints(d.allowInsecurePushEndpoints());
        if (d.pushHostAllowList() != null) {
            List<String> hosts = new ArrayList<>();
            d.pushHostAllowList().stream().map(h -> h.trim().toLowerCase(Locale.ROOT)).filter(h -> !h.isEmpty())
                    .distinct().forEach(hosts::add);
            s.getPushHostAllowList().clear();
            s.getPushHostAllowList().addAll(hosts);
        }
        return settings.save(s);
    }

    @Transactional(readOnly = true)
    public List<NotificationType> types() {
        return types.findAll().stream().sorted((a, b) -> a.getCode().compareTo(b.getCode())).toList();
    }

    @Transactional
    public NotificationType updateType(String code, NotificationTypeRequest r) {
        NotificationType t = types.findById(code)
                .orElseThrow(() -> new NotFoundException("Notification type " + code + " not found"));
        if (r.name() != null) t.setName(r.name().trim());
        if (r.active() != null) t.setActive(r.active());
        if (r.email() != null) t.setEmail(r.email());
        if (r.push() != null) t.setPush(r.push());
        if (r.titleTemplate() != null) t.setTitleTemplate(r.titleTemplate());
        if (r.bodyTemplate() != null) t.setBodyTemplate(r.bodyTemplate());
        if (r.link() != null) t.setLink(r.link().isBlank() ? null : r.link().trim());
        return types.save(t);
    }
}
