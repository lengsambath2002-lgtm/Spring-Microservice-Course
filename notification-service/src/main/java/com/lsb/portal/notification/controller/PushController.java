package com.lsb.portal.notification.controller;

import com.lsb.portal.notification.dto.PushSubscriptionRequest;
import com.lsb.portal.notification.service.CurrentUser;
import com.lsb.portal.notification.service.Me;
import com.lsb.portal.notification.service.PushSubscriptionService;
import com.lsb.portal.notification.service.SettingsService;
import com.lsb.portal.notification.service.VapidKeyStore;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

// Browser (web) push: the public key to subscribe with, and the subscriptions of the caller
@RestController
@RequestMapping("/api/notifications/push")
@RequiredArgsConstructor
public class PushController {

    private final VapidKeyStore keys;
    private final SettingsService settings;
    private final PushSubscriptionService subscriptions;
    private final CurrentUser currentUser;

    @GetMapping("/public-key")
    @Operation(summary = "The VAPID public key for PushManager.subscribe(), and whether HR turned push on")
    public Map<String, Object> publicKey() {
        Me me = currentUser.get();
        return Map.of("publicKey", keys.keys().publicKeyBase64(), "enabled", settings.current().isPushEnabled(),
                "subscriptions", subscriptions.count(me));
    }

    @PostMapping("/subscriptions")
    @Operation(summary = "Register this browser")
    public ResponseEntity<Map<String, Long>> subscribe(@Valid @RequestBody PushSubscriptionRequest request) {
        Long id = subscriptions.subscribe(currentUser.get(), request).getId();
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("id", id));
    }

    @DeleteMapping("/subscriptions")
    @Operation(summary = "Unregister a browser of mine")
    public ResponseEntity<Void> unsubscribe(@RequestParam String endpoint) {
        subscriptions.unsubscribe(currentUser.get(), endpoint);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/test")
    @Operation(summary = "Send a test push to my browsers")
    public Map<String, Integer> test() {
        return Map.of("delivered", subscriptions.test(currentUser.get()));
    }
}
