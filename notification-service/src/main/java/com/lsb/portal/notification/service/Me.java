package com.lsb.portal.notification.service;

import java.util.List;

// The caller: e-mail (the key of personal notifications), roles, department code, and the
// audiences they belong to ("ALL", "ROLE:...", "DEPT:...").
public record Me(String email, List<String> roles, String departmentCode, String token) {

    public List<String> audiences() {
        var list = new java.util.ArrayList<String>();
        list.add(NotificationService.ALL);
        roles.forEach(r -> list.add(NotificationService.ROLE + r));
        if (departmentCode != null) {
            list.add(NotificationService.DEPT + departmentCode);
        }
        return list;
    }
}
