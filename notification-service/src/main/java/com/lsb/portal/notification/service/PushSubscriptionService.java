package com.lsb.portal.notification.service;

import com.lsb.portal.notification.dto.PushSubscriptionRequest;
import com.lsb.portal.notification.entity.Notification;
import com.lsb.portal.notification.entity.NotificationSettings;
import com.lsb.portal.notification.entity.PushSubscription;
import com.lsb.portal.notification.exception.BadRequestException;
import com.lsb.portal.notification.exception.NotFoundException;
import com.lsb.portal.notification.repository.PushSubscriptionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Service
@RequiredArgsConstructor
public class PushSubscriptionService {

    private static final int MAX_PER_PERSON = 10;

    private final PushSubscriptionRepository repository;
    private final PushEndpointPolicy endpoints;
    private final SettingsService settings;
    private final WebPushSender sender;
    private final Clock clock;

    @Transactional
    public PushSubscription subscribe(Me me, PushSubscriptionRequest r) {
        endpoints.check(r.endpoint(), settings.current());
        byte[] key;
        byte[] auth;
        try {
            key = WebPushCrypto.unb64(r.keys().p256dh());
            auth = WebPushCrypto.unb64(r.keys().auth());
            WebPushCrypto.publicKey(key);
        } catch (Exception ex) {
            throw new BadRequestException("keys.p256dh must be the browser's P-256 public key (base64url)");
        }
        if (auth.length != 16) {
            throw new BadRequestException("keys.auth must be 16 bytes (base64url)");
        }
        PushSubscription s = repository.findByEndpoint(r.endpoint()).orElseGet(PushSubscription::new);
        if (s.getId() == null && repository.countByEmail(me.email()) >= MAX_PER_PERSON) {
            throw new BadRequestException("At most " + MAX_PER_PERSON + " browsers per person: unsubscribe an old one");
        }
        s.setEndpoint(r.endpoint());
        s.setP256dh(r.keys().p256dh());
        s.setAuth(r.keys().auth());
        s.setEmail(me.email());
        s.setRoles("," + String.join(",", me.roles()) + ",");
        s.setDepartmentCode(me.departmentCode());
        if (s.getCreatedAt() == null) {
            s.setCreatedAt(Instant.now(clock));
        }
        return repository.save(s);
    }

    @Transactional
    public void unsubscribe(Me me, String endpoint) {
        PushSubscription s = repository.findByEndpoint(endpoint)
                .filter(x -> x.getEmail().equals(me.email()))
                .orElseThrow(() -> new NotFoundException("No such subscription of yours"));
        repository.delete(s);
    }

    /** Sends a test push to all of the caller's browsers; answers how many push services accepted it. */
    public int test(Me me) {
        NotificationSettings s = settings.current();
        Notification n = new Notification();
        n.setId(0L);
        n.setType("TEST");
        n.setTitle("Notifications work 🎉");
        n.setBody("This browser will now show portal notifications.");
        n.setLink("/notifications");
        int ok = 0;
        for (PushSubscription sub : repository.findByEmail(me.email())) {
            int status = sender.send(sub, n, s);
            if (status >= 200 && status < 300) {
                ok++;
            }
        }
        return ok;
    }

    public long count(Me me) {
        return repository.countByEmail(me.email());
    }
}
