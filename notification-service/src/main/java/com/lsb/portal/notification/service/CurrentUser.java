package com.lsb.portal.notification.service;

import com.lsb.portal.notification.exception.BadRequestException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// Who calls: e-mail and roles come from the JWT; the department code from employee-service and
// department-service (with the caller's own token), cached 5 minutes. If they are down, department
// broadcasts are simply not shown until they are back.
@Slf4j
@Component
public class CurrentUser {

    private static final Duration CACHE = Duration.ofMinutes(5);

    private record Cached(String code, Instant until) {
    }

    private record EmployeeMe(Long departmentId) {
    }

    private record DepartmentDto(String code) {
    }

    private final RestClient http;
    private final Map<String, Cached> departments = new ConcurrentHashMap<>();

    public CurrentUser(RestClient.Builder loadBalanced) {
        this.http = loadBalanced.build();
    }

    public Me get() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (!(auth instanceof JwtAuthenticationToken jwt)) {
            throw new BadRequestException("Sign in with a Keycloak token");
        }
        String email = jwt.getToken().getClaimAsString("email");
        if (email == null || email.isBlank()) {
            throw new BadRequestException("Your login has no e-mail address: ask HR to add one in Keycloak");
        }
        email = email.toLowerCase(Locale.ROOT);
        List<String> roles = auth.getAuthorities().stream().map(GrantedAuthority::getAuthority)
                .filter(a -> a.startsWith("ROLE_")).map(a -> a.substring(5)).sorted().toList();
        String token = jwt.getToken().getTokenValue();
        return new Me(email, roles, departmentCode(email, token), token);
    }

    private String departmentCode(String email, String token) {
        Cached c = departments.get(email);
        if (c != null && c.until().isAfter(Instant.now())) {
            return c.code();
        }
        String code = null;
        try {
            EmployeeMe me = http.get().uri("http://employee-service/api/employees/me")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token).retrieve().body(EmployeeMe.class);
            if (me != null && me.departmentId() != null) {
                DepartmentDto d = http.get().uri("http://department-service/api/departments/{id}", me.departmentId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token).retrieve().body(DepartmentDto.class);
                code = d == null ? null : d.code();
            }
            departments.put(email, new Cached(code, Instant.now().plus(CACHE)));
        } catch (RuntimeException ex) {
            log.debug("No department for {} right now: {}", email, ex.toString());
            if (c != null) {
                return c.code();
            }
        }
        return code;
    }
}
