package com.lsb.portal.announcement.controller;

import com.lsb.portal.announcement.dto.CreateAnnouncementRequest;
import com.lsb.portal.announcement.messaging.AnnouncementPublishedEvent;
import com.lsb.portal.announcement.service.AnnouncementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/announcements")
@Tag(name = "Announcements")
@RequiredArgsConstructor
public class AnnouncementController {

    private final AnnouncementService service;

    // 202 Accepted, not 201: the announcement is handed to Kafka; consumers process it later (async)
    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "Publish an announcement to Kafka (HR_ADMIN)")
    public AnnouncementPublishedEvent publish(@Valid @RequestBody CreateAnnouncementRequest request,
                                              Authentication authentication) {
        return service.publish(request, authentication.getName());   // "hana" (preferred_username)
    }

    @GetMapping
    @Operation(summary = "Recent announcements (newest first)")
    public List<AnnouncementPublishedEvent> recent() {
        return service.recent();
    }
}
