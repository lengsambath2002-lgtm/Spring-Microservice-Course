package com.lsb.portal.notification.controller;

import com.lsb.portal.notification.config.SecurityConfig;
import com.lsb.portal.notification.dto.NotificationTypeResponse;
import com.lsb.portal.notification.entity.NotificationType;
import com.lsb.portal.notification.service.CurrentUser;
import com.lsb.portal.notification.service.InboxService;
import com.lsb.portal.notification.service.Me;
import com.lsb.portal.notification.service.PushSubscriptionService;
import com.lsb.portal.notification.service.SettingsService;
import com.lsb.portal.notification.service.VapidKeyStore;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({NotificationController.class, NotificationSettingsController.class, PushController.class})
@Import(SecurityConfig.class)
class NotificationControllerTest {

    @Autowired
    MockMvc mvc;
    @MockitoBean
    InboxService inbox;
    @MockitoBean
    CurrentUser currentUser;
    @MockitoBean
    SettingsService settings;
    @MockitoBean
    PushSubscriptionService subscriptions;
    @MockitoBean
    VapidKeyStore keys;
    @MockitoBean
    org.springframework.security.oauth2.jwt.JwtDecoder jwtDecoder;

    @Test
    void anyoneSignedInCountsTheirUnread() throws Exception {
        Me me = new Me("alice@lsb.com", List.of("EMPLOYEE"), null, "t");
        when(currentUser.get()).thenReturn(me);
        when(inbox.unreadCount(me)).thenReturn(3L);
        mvc.perform(get("/api/notifications/me/unread-count").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_EMPLOYEE"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.count").value(3));
    }

    @Test
    void noTokenIs401() throws Exception {
        mvc.perform(get("/api/notifications/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void onlyHrChangesTypes() throws Exception {
        mvc.perform(put("/api/notifications/types/ANNOUNCEMENT").contentType(MediaType.APPLICATION_JSON).content("{\"push\":false}")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_EMPLOYEE"))))
                .andExpect(status().isForbidden());

        NotificationType t = new NotificationType("ANNOUNCEMENT", "Announcements", false, false, "{title}", "{body}", "/announcements");
        when(settings.updateType(eq("ANNOUNCEMENT"), any())).thenReturn(t);
        mvc.perform(put("/api/notifications/types/ANNOUNCEMENT").contentType(MediaType.APPLICATION_JSON).content("{\"push\":false}")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_HR_ADMIN"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.push").value(false));
    }

    @Test
    void badSettingsAre400() throws Exception {
        mvc.perform(put("/api/notifications/settings").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"keepDays\":0,\"pushHostAllowList\":[\"http://x\"]}")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_HR_ADMIN"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.keepDays").exists());
    }

    @Test
    void typesAreListedForHr() throws Exception {
        when(settings.types()).thenReturn(List.of(new NotificationType("X", "x", true, true, "t", "b", "/")));
        mvc.perform(get("/api/notifications/types").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_HR_ADMIN"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].code").value("X"));
        NotificationTypeResponse.of(new NotificationType("X", "x", true, true, "t", "b", "/"));
    }
}
