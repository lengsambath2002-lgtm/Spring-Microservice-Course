package com.lsb.portal.attendance.config;

import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

// Topic 16/17: employee-service is a resource server too, so a Feign call without a token gets 401.
// This interceptor copies the caller's own JWT onto every Feign request ("token relay"):
//
//   Alice ──Bearer JWT──► gateway ──► leave-service ──Feign + same Bearer JWT──► employee-service
@Configuration
public class FeignConfig {

    @Bean
    RequestInterceptor bearerTokenRelay() {
        return template -> {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth instanceof JwtAuthenticationToken jwt) {
                template.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt.getToken().getTokenValue());
            }
        };
    }
}
