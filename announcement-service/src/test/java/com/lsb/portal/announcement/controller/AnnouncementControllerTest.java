package com.lsb.portal.announcement.controller;

import com.lsb.portal.announcement.config.SecurityConfig;
import com.lsb.portal.announcement.messaging.AnnouncementPublishedEvent;
import com.lsb.portal.announcement.service.AnnouncementService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AnnouncementController.class)
@Import(SecurityConfig.class)
class AnnouncementControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    AnnouncementService service;

    @MockitoBean
    JwtDecoder jwtDecoder;

    static final String BODY = """
            {"title":"Office closed","body":"Closed on Friday for maintenance","audience":"ALL"}""";

    static final AnnouncementPublishedEvent EVENT = new AnnouncementPublishedEvent(
            "id-1", "Office closed", "Closed on Friday for maintenance", "ALL", "hana", Instant.now());

    @Test
    void publish_asHrAdmin_is202() throws Exception {
        when(service.publish(any(), eq("hana"))).thenReturn(EVENT);

        mvc.perform(post("/api/announcements")
                        .with(jwt().jwt(j -> j.subject("hana")).authorities(new SimpleGrantedAuthority("ROLE_HR_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.author").value("hana"));
    }

    @Test
    void publish_asEmployee_is403() throws Exception {
        mvc.perform(post("/api/announcements")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_EMPLOYEE")))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test
    void publish_badAudience_is400() throws Exception {
        mvc.perform(post("/api/announcements")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_HR_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"x","body":"y","audience":"not valid!"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.audience").exists());
    }

    @Test
    void recent_asAnyUser() throws Exception {
        when(service.recent()).thenReturn(List.of(EVENT));

        mvc.perform(get("/api/announcements").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Office closed"));
    }
}
