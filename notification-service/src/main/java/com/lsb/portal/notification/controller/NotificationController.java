package com.lsb.portal.notification.controller;

import com.lsb.portal.notification.dto.NotificationResponse;
import com.lsb.portal.notification.service.CurrentUser;
import com.lsb.portal.notification.service.InboxService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

// Everyone signed in: their own notifications (personal + broadcasts for them)
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final InboxService inbox;
    private final CurrentUser currentUser;

    @GetMapping("/me")
    @Operation(summary = "My notifications, newest first")
    public Page<NotificationResponse> mine(@RequestParam(defaultValue = "false") boolean unreadOnly,
                                           @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
                                           Pageable pageable) {
        return inbox.mine(currentUser.get(), unreadOnly, pageable);
    }

    @GetMapping("/me/unread-count")
    @Operation(summary = "How many I haven't read")
    public Map<String, Long> unread() {
        return Map.of("count", inbox.unreadCount(currentUser.get()));
    }

    @PutMapping("/{id}/read")
    @Operation(summary = "Mark one as read")
    public ResponseEntity<Void> read(@PathVariable long id) {
        inbox.read(currentUser.get(), id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/me/read-all")
    @Operation(summary = "Mark all of mine as read")
    public Map<String, Integer> readAll() {
        return Map.of("updated", inbox.readAll(currentUser.get()));
    }
}
