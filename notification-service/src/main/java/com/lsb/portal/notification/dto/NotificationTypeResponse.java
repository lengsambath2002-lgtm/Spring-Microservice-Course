package com.lsb.portal.notification.dto;

import com.lsb.portal.notification.entity.NotificationType;

public record NotificationTypeResponse(String code, String name, boolean active, boolean email, boolean push,
                                       String titleTemplate, String bodyTemplate, String link) {

    public static NotificationTypeResponse of(NotificationType t) {
        return new NotificationTypeResponse(t.getCode(), t.getName(), t.isActive(), t.isEmail(), t.isPush(),
                t.getTitleTemplate(), t.getBodyTemplate(), t.getLink());
    }
}
