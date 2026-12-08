package com.lsb.portal.notification.service;

import com.lsb.portal.notification.entity.Notification;
import com.lsb.portal.notification.entity.NotificationSettings;
import com.lsb.portal.notification.entity.PushSubscription;
import com.lsb.portal.notification.repository.PushSubscriptionRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

// POSTs one encrypted message to a browser's push service. 404/410 = the browser unsubscribed:
// the subscription is deleted (bizweb did the same).
@Slf4j
@Component
public class WebPushSender {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final VapidKeyStore keys;
    private final PushSubscriptionRepository subscriptions;
    private final PushEndpointPolicy endpoints;
    private final Clock clock;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NEVER).build();

    public WebPushSender(VapidKeyStore keys, PushSubscriptionRepository subscriptions, PushEndpointPolicy endpoints, Clock clock) {
        this.keys = keys;
        this.subscriptions = subscriptions;
        this.endpoints = endpoints;
        this.clock = clock;
    }

    public static byte[] payload(Notification n, NotificationSettings s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("title", n.getTitle());
        m.put("body", Templates.truncate(n.getBody(), 1000));
        m.put("url", n.getLink() == null ? s.getAppUrl() : s.getAppUrl() + n.getLink());
        m.put("tag", n.getType() + "-" + n.getId());
        m.put("id", n.getId());
        return JSON.writeValueAsBytes(m);
    }

    /** @return the HTTP status of the push service, or -1 when it could not be sent */
    public int send(PushSubscription sub, Notification n, NotificationSettings s) {
        try {
            URI endpoint = endpoints.check(sub.getEndpoint(), s);   // the allow list may have changed since
            byte[] body = WebPushCrypto.encrypt(payload(n, s), WebPushCrypto.unb64(sub.getP256dh()),
                    WebPushCrypto.unb64(sub.getAuth()));
            VapidKeyStore.Keys k = keys.keys();
            String audience = endpoint.getScheme() + "://" + endpoint.getHost() + (endpoint.getPort() > 0 ? ":" + endpoint.getPort() : "");
            long exp = Instant.now(clock).plus(Duration.ofHours(12)).getEpochSecond();
            HttpRequest req = HttpRequest.newBuilder(endpoint)
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", WebPushCrypto.vapidHeader(audience, s.getPushSubject(), exp, k.privateKey(), k.publicKey()))
                    .header("TTL", String.valueOf(s.getPushTtlSeconds()))
                    .header("Content-Encoding", "aes128gcm")
                    .header("Content-Type", "application/octet-stream")
                    .header("Urgency", "normal")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                    .build();
            int status = http.send(req, HttpResponse.BodyHandlers.discarding()).statusCode();
            if (status == 404 || status == 410) {
                subscriptions.delete(sub);
                log.info("Push subscription {} expired ({}): removed", sub.getId(), status);
            } else if (status >= 200 && status < 300) {
                sub.setLastSentAt(Instant.now(clock));
                subscriptions.save(sub);
            } else {
                log.warn("Push to subscription {} answered {}", sub.getId(), status);
            }
            return status;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return -1;
        } catch (Exception ex) {
            log.warn("Push to subscription {} failed: {}", sub.getId(), ex.toString());
            return -1;
        }
    }
}
