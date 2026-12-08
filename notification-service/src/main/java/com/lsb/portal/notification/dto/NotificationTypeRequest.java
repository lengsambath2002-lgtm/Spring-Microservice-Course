package com.lsb.portal.notification.dto;

import jakarta.validation.constraints.Size;

// PUT /api/notifications/types/{code} (null = keep). Templates: see Templates for the {placeholders}.
public record NotificationTypeRequest(
        @Size(min = 1, max = 100) String name,
        Boolean active,
        Boolean email,
        Boolean push,
        @Size(min = 1, max = 200) String titleTemplate,
        @Size(max = 1000) String bodyTemplate,
        @Size(max = 300) String link) {
}
