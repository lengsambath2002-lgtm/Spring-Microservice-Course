package com.lsb.portal.announcement.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// audience = "ALL" or a department code ("IT", "HR"...). It becomes the Kafka record KEY,
// so all announcements for one audience land in the same partition, in order.
public record CreateAnnouncementRequest(
        @NotBlank @Size(max = 200) String title,
        @NotBlank @Size(max = 2000) String body,
        @Pattern(regexp = "[A-Z0-9_]{1,20}", message = "must be ALL or a department code like IT") String audience
) {

    public String audienceOrAll() {
        return audience == null || audience.isBlank() ? "ALL" : audience;
    }
}
