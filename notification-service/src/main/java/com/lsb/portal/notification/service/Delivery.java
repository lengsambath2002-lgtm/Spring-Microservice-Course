package com.lsb.portal.notification.service;

import com.lsb.portal.notification.entity.Notification;
import com.lsb.portal.notification.entity.NotificationSettings;
import com.lsb.portal.notification.entity.NotificationType;
import com.lsb.portal.notification.entity.PushSubscription;
import com.lsb.portal.notification.repository.PushSubscriptionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.ExecutorService;

// Sends a saved notification out: e-mail (personal ones) and web push. Off the event thread;
// a failure is logged, the in-app notification is there anyway.
@Slf4j
@Component
@RequiredArgsConstructor
public class Delivery {

    private final SettingsService settings;
    private final PushSubscriptionRepository subscriptions;
    private final WebPushSender push;
    private final ObjectProvider<JavaMailSender> mail;
    private final ExecutorService deliveryExecutor;

    public void deliver(Notification n, NotificationType type) {
        NotificationSettings s = settings.current();
        boolean email = s.isEmailEnabled() && type.isEmail() && !n.isBroadcast();
        boolean webPush = s.isPushEnabled() && type.isPush();
        if (email || webPush) {
            deliveryExecutor.execute(() -> {
                if (email) {
                    sendEmail(n, s);
                }
                if (webPush) {
                    sendPush(n, s);
                }
            });
        }
    }

    void sendEmail(Notification n, NotificationSettings s) {
        JavaMailSender sender = mail.getIfAvailable();
        if (sender == null) {
            log.info("No mail server configured: e-mail to {} not sent", n.getRecipientEmail());
            return;
        }
        try {
            SimpleMailMessage m = new SimpleMailMessage();
            m.setFrom(s.getEmailFrom());
            m.setTo(n.getRecipientEmail());
            m.setSubject(n.getTitle());
            m.setText((n.getBody() == null ? "" : n.getBody() + "\n\n")
                    + (n.getLink() == null ? "" : "Open the portal: " + s.getAppUrl() + n.getLink() + "\n")
                    + "\n— Company Portal (you get this because of your notification settings)");
            sender.send(m);
            log.info("✉️ e-mail to {}: {}", n.getRecipientEmail(), n.getTitle());
        } catch (RuntimeException ex) {
            log.warn("E-mail to {} failed: {}", n.getRecipientEmail(), ex.toString());
        }
    }

    void sendPush(Notification n, NotificationSettings s) {
        for (PushSubscription sub : targets(n)) {
            push.send(sub, n, s);
        }
    }

    List<PushSubscription> targets(Notification n) {
        if (!n.isBroadcast()) {
            return subscriptions.findByEmail(n.getRecipientEmail());
        }
        String a = n.getAudience();
        if (NotificationService.ALL.equals(a)) {
            return subscriptions.findAll();
        }
        if (a.startsWith(NotificationService.ROLE)) {
            return subscriptions.findByRolesContaining("," + a.substring(NotificationService.ROLE.length()) + ",");
        }
        if (a.startsWith(NotificationService.DEPT)) {
            return subscriptions.findByDepartmentCode(a.substring(NotificationService.DEPT.length()));
        }
        return List.of();
    }
}
