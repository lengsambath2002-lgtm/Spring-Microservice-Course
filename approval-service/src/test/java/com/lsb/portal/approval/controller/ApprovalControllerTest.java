package com.lsb.portal.approval.controller;

import com.lsb.portal.approval.config.SecurityConfig;
import com.lsb.portal.approval.service.ApprovalLineService;
import com.lsb.portal.approval.service.ApprovalService;
import com.lsb.portal.approval.service.ApprovalSettingsService;
import com.lsb.portal.approval.service.EmployeeLookup;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Roles: approve / reject / inbox for MANAGER or HR; lines and settings changed by HR only.
@WebMvcTest({ApprovalController.class, ApprovalLineController.class, ApprovalSettingsController.class})
@Import(SecurityConfig.class)
class ApprovalControllerTest {

    @Autowired MockMvc mvc;

    @MockitoBean ApprovalService approvals;
    @MockitoBean ApprovalLineService lines;
    @MockitoBean ApprovalSettingsService settings;
    @MockitoBean EmployeeLookup employees;
    @MockitoBean JwtDecoder jwtDecoder;

    static final RequestPostProcessor ALICE = jwt().authorities(new SimpleGrantedAuthority("ROLE_EMPLOYEE"));
    static final RequestPostProcessor BOB = jwt().authorities(new SimpleGrantedAuthority("ROLE_EMPLOYEE"),
            new SimpleGrantedAuthority("ROLE_MANAGER"));
    static final RequestPostProcessor HANA = jwt().authorities(new SimpleGrantedAuthority("ROLE_EMPLOYEE"),
            new SimpleGrantedAuthority("ROLE_HR_ADMIN"));

    static final String LINE = """
            {"approvers":[{"level":1,"approverId":2}]}""";

    @Test
    void noToken_is401() throws Exception {
        mvc.perform(get("/api/approvals/inbox")).andExpect(status().isUnauthorized());
    }

    @Test
    void employees_cantApproveOrSeeAnInbox() throws Exception {
        mvc.perform(put("/api/approvals/7/approve").with(ALICE)).andExpect(status().isForbidden());
        mvc.perform(get("/api/approvals/inbox").with(ALICE)).andExpect(status().isForbidden());
        verifyNoInteractions(approvals);
    }

    @Test
    void managers_approve() throws Exception {
        mvc.perform(put("/api/approvals/7/approve").with(BOB)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"note\":\"ok\"}"))
                .andExpect(status().isOk());
        verify(approvals).decide(eq(7L), any(), anyBoolean(), any(), eq("ok"));
    }

    @Test
    void onlyHr_changesLines() throws Exception {
        mvc.perform(put("/api/approvals/lines/4?type=LEAVE").with(BOB)
                .contentType(MediaType.APPLICATION_JSON).content(LINE)).andExpect(status().isForbidden());
        mvc.perform(put("/api/approvals/lines/4?type=LEAVE").with(HANA)
                .contentType(MediaType.APPLICATION_JSON).content(LINE)).andExpect(status().isOk());
        verify(lines).assign(eq(4L), eq("LEAVE"), any());
    }

    @Test
    void bulkLines_needEmployees() throws Exception {
        mvc.perform(put("/api/approvals/lines").with(HANA).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"employeeIds\":[],\"approvers\":[]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void requestTypes_onlySafeServiceNamesAndPaths() throws Exception {
        org.mockito.Mockito.when(settings.updateType(any(), any())).thenReturn(
                new com.lsb.portal.approval.entity.RequestType("TRIP", "Trip", "trip-service", "/api/trips/{id}/approval-check"));
        mvc.perform(put("/api/approvals/types/TRIP").with(HANA).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Trip\",\"serviceName\":\"evil.com:80\",\"checkPath\":\"/api/t/{id}\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/approvals/types/TRIP").with(HANA).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Trip\",\"serviceName\":\"trip-service\",\"checkPath\":\"/actuator/env\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/approvals/types/TRIP").with(HANA).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Trip\",\"serviceName\":\"trip-service\",\"checkPath\":\"/api/trips/{id}/approval-check\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void onlyHr_changesSettings() throws Exception {
        mvc.perform(put("/api/approvals/settings").with(BOB).contentType(MediaType.APPLICATION_JSON)
                .content("{\"maxLevels\":3,\"hrCanDecideAnyStage\":false}")).andExpect(status().isForbidden());
        verifyNoInteractions(settings);
    }
}
