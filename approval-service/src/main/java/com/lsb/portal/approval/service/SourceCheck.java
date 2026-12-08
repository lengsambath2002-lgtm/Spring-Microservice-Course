package com.lsb.portal.approval.service;

import com.lsb.portal.approval.entity.Approval;
import com.lsb.portal.approval.entity.RequestType;
import com.lsb.portal.approval.exception.ConflictException;
import com.lsb.portal.approval.exception.ServiceUnavailableException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.Map;

// Before the final approval, ask the owning service whether its rules still allow it
// (e.g. HR lowered the leave balance since the request). The approver's own token is sent along.
@Slf4j
@Component
public class SourceCheck {

    private final RestClient rest;

    public SourceCheck(RestClient.Builder loadBalancedRestClientBuilder) {
        this.rest = loadBalancedRestClientBuilder.build();
    }

    public void requireApprovable(RequestType type, Approval approval) {
        if (type.getCheckPath() == null || type.getCheckPath().isBlank()) {
            return;
        }
        String url = "http://" + type.getServiceName() + type.getCheckPath().replace("{id}", String.valueOf(approval.getReferenceId()));
        try {
            rest.get().uri(url).headers(this::bearer).retrieve().toBodilessEntity();
        } catch (RestClientResponseException ex) {
            HttpStatusCode status = ex.getStatusCode();
            if (status.value() == 409 || status.value() == 400 || status.value() == 404) {
                String detail = detail(ex);
                throw new ConflictException(detail != null ? detail : type.getName() + " request can't be approved any more");
            }
            log.warn("Check {} failed: {}", url, ex.toString());
            throw new ServiceUnavailableException(type.getServiceName() + " could not confirm the request, try again later");
        } catch (RestClientException ex) {
            log.warn("Check {} failed: {}", url, ex.toString());
            throw new ServiceUnavailableException(type.getServiceName() + " is unavailable, try again later");
        }
    }

    private void bearer(HttpHeaders headers) {
        if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken jwt) {
            headers.setBearerAuth(jwt.getToken().getTokenValue());
        }
    }

    @SuppressWarnings("unchecked")
    private static String detail(RestClientResponseException ex) {
        try {
            Map<String, Object> body = ex.getResponseBodyAs(Map.class);
            return body == null ? null : (String) body.get("detail");
        } catch (RuntimeException e) {
            return null;
        }
    }
}
