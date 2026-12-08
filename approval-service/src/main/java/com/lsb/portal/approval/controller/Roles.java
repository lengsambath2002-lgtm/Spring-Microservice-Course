package com.lsb.portal.approval.controller;

import org.springframework.security.core.Authentication;

final class Roles {

    private Roles() {
    }

    static boolean has(Authentication auth, String role) {
        return auth != null && auth.getAuthorities().stream().anyMatch(a -> ("ROLE_" + role).equals(a.getAuthority()));
    }

    static boolean isHr(Authentication auth) {
        return has(auth, "HR_ADMIN");
    }
}
