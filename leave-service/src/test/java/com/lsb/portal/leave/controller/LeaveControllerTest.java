package com.lsb.portal.leave.controller;

import com.lsb.portal.leave.config.SecurityConfig;
import com.lsb.portal.leave.dto.LeaveResponse;
import com.lsb.portal.leave.entity.LeaveStatus;
import com.lsb.portal.leave.entity.Shift;
import com.lsb.portal.leave.exception.ForbiddenException;
import com.lsb.portal.leave.service.LeaveService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Topic 5 + 17: status codes and role checks of the leave API.
@WebMvcTest(LeaveController.class)
@Import(SecurityConfig.class)
class LeaveControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    LeaveService service;

    @MockitoBean
    JwtDecoder jwtDecoder;

    static final RequestPostProcessor ALICE = jwt().jwt(j -> j.subject("kc-alice"))
            .authorities(new SimpleGrantedAuthority("ROLE_EMPLOYEE"));
    static final RequestPostProcessor BOB = jwt().jwt(j -> j.subject("kc-bob"))
            .authorities(new SimpleGrantedAuthority("ROLE_EMPLOYEE"), new SimpleGrantedAuthority("ROLE_MANAGER"));
    static final RequestPostProcessor HANA = jwt().jwt(j -> j.subject("kc-hana"))
            .authorities(new SimpleGrantedAuthority("ROLE_EMPLOYEE"), new SimpleGrantedAuthority("ROLE_HR_ADMIN"));

    static final String BODY = """
            {"type":"ANNUAL_LEAVE","startDate":"2027-01-11","endDate":"2027-01-15","reason":"Family trip"}""";

    static LeaveResponse leave(LeaveStatus status) {
        return new LeaveResponse(5L, 2L, "Alice Smith", 1L, "ANNUAL_LEAVE",
                LocalDate.of(2027, 1, 11), Shift.MORNING, LocalDate.of(2027, 1, 15), Shift.AFTERNOON, 5.0,
                "Family trip", status, status.name(), List.of(1L), null, List.of(), null, null, null);
    }

    @Test
    void noToken_is401() throws Exception {
        mvc.perform(post("/api/leaves").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void request_is201() throws Exception {
        when(service.request(any(), any())).thenReturn(leave(LeaveStatus.PENDING));

        mvc.perform(post("/api/leaves").with(ALICE).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.days").value(5.0))
                .andExpect(jsonPath("$.startDate").value("2027-01-11"));
    }

    @Test
    void request_missingType_is400() throws Exception {
        mvc.perform(post("/api/leaves").with(ALICE).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"startDate":"2027-01-11","endDate":"2027-01-15"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.type").exists());
    }

    @Test
    void approve_withoutManagerOrHrRole_is403() throws Exception {
        mvc.perform(put("/api/leaves/5/approve").with(ALICE)).andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test
    void approve_asManager_is200() throws Exception {
        when(service.approve(eq(5L), any(), eq(false), isNull())).thenReturn(leave(LeaveStatus.APPROVED));

        mvc.perform(put("/api/leaves/5/approve").with(BOB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));
    }

    @Test
    void approve_asHr_passesTheHrFlagAndTheNote() throws Exception {
        when(service.approve(eq(5L), any(), eq(true), eq("certificate ok"))).thenReturn(leave(LeaveStatus.APPROVED));

        mvc.perform(put("/api/leaves/5/approve").with(HANA).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"note":"certificate ok"}"""))
                .andExpect(status().isOk());
        verify(service).approve(eq(5L), any(), eq(true), eq("certificate ok"));
    }

    @Test
    void approve_notTheirTurn_is403ProblemDetail() throws Exception {
        when(service.approve(eq(5L), any(), eq(false), any())).thenThrow(new ForbiddenException("Not your turn yet"));

        mvc.perform(put("/api/leaves/5/approve").with(BOB))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("Not your turn yet"));
    }

    @Test
    void hrList_needsHrRole() throws Exception {
        mvc.perform(get("/api/leaves/hr/pending").with(BOB)).andExpect(status().isForbidden());
        mvc.perform(get("/api/leaves/hr/pending").with(HANA)).andExpect(status().isOk());
    }
}
