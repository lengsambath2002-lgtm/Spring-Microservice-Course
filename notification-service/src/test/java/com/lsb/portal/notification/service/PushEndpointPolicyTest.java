package com.lsb.portal.notification.service;

import com.lsb.portal.notification.entity.NotificationSettings;
import com.lsb.portal.notification.exception.BadRequestException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PushEndpointPolicyTest {

    PushEndpointPolicy policy = new PushEndpointPolicy();
    NotificationSettings s = new NotificationSettings();

    @Test
    void knownPushServicesAreAccepted() {
        assertThat(policy.check("https://fcm.googleapis.com/fcm/send/abc", s).getHost()).isEqualTo("fcm.googleapis.com");
        assertThat(policy.check("https://wns2-par02p.notify.windows.com/w/?token=x", s)).isNotNull();
        assertThat(policy.check("https://web.push.apple.com/QGx", s)).isNotNull();
    }

    @Test
    void anythingElseIsRefused() {
        for (String bad : List.of("https://evil.com/x", "http://fcm.googleapis.com/x", "https://fcm.googleapis.com.evil.com/x",
                "https://notify.windows.com.evil.com/x", "https://user@fcm.googleapis.com/x", "file:///etc/passwd",
                "https://localhost:8080/actuator", "not a url")) {
            assertThatThrownBy(() -> policy.check(bad, s)).as(bad).isInstanceOf(BadRequestException.class);
        }
    }

    @Test
    void hrControlsTheList() {
        s.setPushHostAllowList(new java.util.ArrayList<>(List.of("push.example.org")));
        s.setAllowInsecurePushEndpoints(true);
        assertThat(policy.check("http://push.example.org/1", s)).isNotNull();
        assertThatThrownBy(() -> policy.check("https://fcm.googleapis.com/x", s)).isInstanceOf(BadRequestException.class);
    }
}
