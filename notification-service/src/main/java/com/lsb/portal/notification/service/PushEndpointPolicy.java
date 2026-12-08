package com.lsb.portal.notification.service;

import com.lsb.portal.notification.entity.NotificationSettings;
import com.lsb.portal.notification.exception.BadRequestException;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.Locale;

// The browser tells us where to POST its pushes. Only known push services (HR's allow list) are
// accepted, over https, so the server can't be used to call internal addresses.
@Component
public class PushEndpointPolicy {

    public URI check(String endpoint, NotificationSettings s) {
        URI uri;
        try {
            uri = URI.create(endpoint);
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("The push endpoint is not a URL");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        boolean secure = scheme.equals("https");
        if (!secure && !(scheme.equals("http") && s.isAllowInsecurePushEndpoints())) {
            throw new BadRequestException("The push endpoint must use https");
        }
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        if (uri.getUserInfo() != null || host.isEmpty() || !allowed(host, s)) {
            throw new BadRequestException("Push service '" + host + "' is not in the allow list (HR: notification settings)");
        }
        return uri;
    }

    static boolean allowed(String host, NotificationSettings s) {
        for (String entry : s.getPushHostAllowList()) {
            String e = entry.trim().toLowerCase(Locale.ROOT);
            if (e.isEmpty()) {
                continue;
            }
            if (e.startsWith(".") ? host.endsWith(e) : host.equals(e)) {
                return true;
            }
        }
        return false;
    }
}
