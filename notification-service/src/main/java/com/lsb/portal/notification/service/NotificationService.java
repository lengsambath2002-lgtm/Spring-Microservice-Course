package com.lsb.portal.notification.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// "Sends" a notification. For the course it writes a log line:
//     docker compose logs -f notification-service
// Stretch goal: send a real e-mail with spring-boot-starter-mail + Mailpit.
@Slf4j
@Service
public class NotificationService {

    private final List<String> sent = Collections.synchronizedList(new ArrayList<>());

    public void notify(String to, String message) {
        String line = "🔔 To " + (to == null ? "(unknown, employee-service was down)" : to) + ": " + message;
        sent.add(line);
        log.info(line);
    }

    public void broadcast(String audience, String message) {
        String line = "📢 [" + audience + "] " + message;
        sent.add(line);
        log.info(line);
    }

    // What was sent so far (used by tests)
    public List<String> sent() {
        return List.copyOf(sent);
    }
}
