package com.lsb.portal.overtime.controller;

import org.springframework.security.core.Authentication;

final class Roles {

    private Roles() {
    }

    static boolean isHr(Authentication auth) {
        return auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_HR_ADMIN".equals(a.getAuthority()));
    }
}
