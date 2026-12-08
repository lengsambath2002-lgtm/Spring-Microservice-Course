package com.lsb.portal.notification.dto;

import com.lsb.portal.notification.entity.NotificationSettings;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

// GET and PUT /api/notifications/settings (PUT: null = keep)
public record NotificationSettingsDto(
        Boolean emailEnabled,
        Boolean pushEnabled,
        @Size(max = 200) String emailFrom,
        @Size(max = 200) @Pattern(regexp = "https?://[^\\s]+", message = "must start with http:// or https://") String appUrl,
        @Size(max = 200) @Pattern(regexp = "(mailto:|https://)[^\\s]+", message = "must be mailto:... or https://...") String pushSubject,
        @Min(60) @Max(2419200) Integer pushTtlSeconds,
        @Min(1) @Max(3650) Integer keepDays,
        @Size(max = 50) List<@Size(max = 200) @Pattern(regexp = "\\.?[a-zA-Z0-9.-]+", message = "a host name, or .domain for all hosts under it") String> pushHostAllowList,
        Boolean allowInsecurePushEndpoints) {

    public static NotificationSettingsDto of(NotificationSettings s) {
        return new NotificationSettingsDto(s.isEmailEnabled(), s.isPushEnabled(), s.getEmailFrom(), s.getAppUrl(),
                s.getPushSubject(), s.getPushTtlSeconds(), s.getKeepDays(), List.copyOf(s.getPushHostAllowList()),
                s.isAllowInsecurePushEndpoints());
    }
}
