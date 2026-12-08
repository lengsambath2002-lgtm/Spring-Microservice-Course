package com.lsb.portal.notification.controller;

import com.lsb.portal.notification.dto.NotificationSettingsDto;
import com.lsb.portal.notification.dto.NotificationTypeRequest;
import com.lsb.portal.notification.dto.NotificationTypeResponse;
import com.lsb.portal.notification.service.SettingsService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// HR: what is sent, on which channels, with which words
@RestController
@RequestMapping("/api/notifications")
@PreAuthorize("hasRole('HR_ADMIN')")
@RequiredArgsConstructor
public class NotificationSettingsController {

    private final SettingsService settings;

    @GetMapping("/settings")
    @Operation(summary = "Global settings (channels, sender, links, push allow list, retention)")
    public NotificationSettingsDto get() {
        return NotificationSettingsDto.of(settings.current());
    }

    @PutMapping("/settings")
    @Operation(summary = "Change them (null = keep)")
    public NotificationSettingsDto update(@Valid @RequestBody NotificationSettingsDto dto) {
        return NotificationSettingsDto.of(settings.update(dto));
    }

    @GetMapping("/types")
    @Operation(summary = "Notification types: on/off, channels, templates")
    public List<NotificationTypeResponse> types() {
        return settings.types().stream().map(NotificationTypeResponse::of).toList();
    }

    @PutMapping("/types/{code}")
    @Operation(summary = "Change a type (null = keep)")
    public NotificationTypeResponse updateType(@PathVariable String code, @Valid @RequestBody NotificationTypeRequest request) {
        return NotificationTypeResponse.of(settings.updateType(code, request));
    }
}
