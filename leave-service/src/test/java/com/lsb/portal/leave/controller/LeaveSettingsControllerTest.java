package com.lsb.portal.leave.controller;

import com.lsb.portal.leave.config.SecurityConfig;
import com.lsb.portal.leave.entity.LeaveType;
import com.lsb.portal.leave.service.LeavePolicyService;
import com.lsb.portal.leave.service.LeaveTypeService;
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

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Everyone reads the leave rules; only HR_ADMIN changes them.
@WebMvcTest(LeaveSettingsController.class)
@Import(SecurityConfig.class)
class LeaveSettingsControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    LeaveTypeService types;

    @MockitoBean
    LeavePolicyService policies;

    @MockitoBean
    JwtDecoder jwtDecoder;

    static final RequestPostProcessor ALICE = jwt().authorities(new SimpleGrantedAuthority("ROLE_EMPLOYEE"));
    static final RequestPostProcessor HANA = jwt()
            .authorities(new SimpleGrantedAuthority("ROLE_EMPLOYEE"), new SimpleGrantedAuthority("ROLE_HR_ADMIN"));

    static final String TYPE_BODY = """
            {"name":"Study Leave","defaultDays":5,"approvalLevels":1,"requiresHrApproval":false,
             "deductsBalance":true,"annualLeaveRules":false}""";

    @Test
    void employees_canListTypes() throws Exception {
        LeaveType annual = new LeaveType("ANNUAL_LEAVE", "Annual Leave");
        when(types.list(false)).thenReturn(List.of(annual));

        mvc.perform(get("/api/leaves/types").with(ALICE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("ANNUAL_LEAVE"));
    }

    @Test
    void employees_cantChangeTypes() throws Exception {
        mvc.perform(put("/api/leaves/types/STUDY_LEAVE").with(ALICE)
                        .contentType(MediaType.APPLICATION_JSON).content(TYPE_BODY))
                .andExpect(status().isForbidden());
        verifyNoInteractions(types);
    }

    @Test
    void hr_createsAType() throws Exception {
        LeaveType study = new LeaveType("STUDY_LEAVE", "Study Leave");
        when(types.save(eq("STUDY_LEAVE"), any())).thenReturn(study);

        mvc.perform(put("/api/leaves/types/STUDY_LEAVE").with(HANA)
                        .contentType(MediaType.APPLICATION_JSON).content(TYPE_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("STUDY_LEAVE"));
    }

    @Test
    void policy_isValidated() throws Exception {
        mvc.perform(put("/api/leaves/policy").with(HANA)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"partTimeAnnualDays\":-1}"))
                .andExpect(status().isBadRequest());
    }
}
