package com.lsb.portal.announcement.service;

import com.lsb.portal.announcement.dto.CreateAnnouncementRequest;
import com.lsb.portal.announcement.messaging.AnnouncementPublishedEvent;
import com.lsb.portal.announcement.messaging.AnnouncementPublisher;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedDeque;

// No database: Kafka is the record of announcements. We only keep the last 50 in memory for GET.
@Service
@RequiredArgsConstructor
public class AnnouncementService {

    static final int KEEP = 50;

    private final AnnouncementPublisher publisher;
    private final Deque<AnnouncementPublishedEvent> recent = new ConcurrentLinkedDeque<>();

    public AnnouncementPublishedEvent publish(CreateAnnouncementRequest request, String author) {
        AnnouncementPublishedEvent event = new AnnouncementPublishedEvent(
                UUID.randomUUID().toString(), request.title(), request.body(),
                request.audienceOrAll(), author, Instant.now());
        publisher.publish(event);
        recent.addFirst(event);
        while (recent.size() > KEEP) {
            recent.pollLast();
        }
        return event;
    }

    public List<AnnouncementPublishedEvent> recent() {
        return new ArrayList<>(recent);
    }
}
