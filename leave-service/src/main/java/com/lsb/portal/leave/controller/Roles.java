package com.lsb.portal.leave.controller;

import org.springframework.security.core.Authentication;

// Role checks that change WHAT a service method does (not only whether it may run: that is @PreAuthorize).
final class Roles {

    private Roles() {
    }

    static boolean isHr(Authentication auth) {
        return auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_HR_ADMIN".equals(a.getAuthority()));
    }
}
