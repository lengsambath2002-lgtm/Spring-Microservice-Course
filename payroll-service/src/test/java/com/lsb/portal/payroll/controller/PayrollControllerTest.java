package com.lsb.portal.payroll.controller;

import com.lsb.portal.payroll.config.SecurityConfig;
import com.lsb.portal.payroll.entity.PayrollPolicy;
import com.lsb.portal.payroll.service.OvertimePayService;
import com.lsb.portal.payroll.service.PayrollPolicyService;
import com.lsb.portal.payroll.service.SalaryFiles;
import com.lsb.portal.payroll.service.WorkingDaysService;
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

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Payroll is HR_ADMIN only, even reading the rules
@WebMvcTest({PayrollSettingsController.class, OvertimePayController.class})
@Import(SecurityConfig.class)
class PayrollControllerTest {

    @Autowired MockMvc mvc;

    @MockitoBean PayrollPolicyService policies;
    @MockitoBean WorkingDaysService workingDays;
    @MockitoBean OvertimePayService overtimePay;
    @MockitoBean SalaryFiles files;
    @MockitoBean JwtDecoder jwtDecoder;

    static final RequestPostProcessor BOB = jwt().authorities(new SimpleGrantedAuthority("ROLE_EMPLOYEE"),
            new SimpleGrantedAuthority("ROLE_MANAGER"));
    static final RequestPostProcessor HANA = jwt().authorities(new SimpleGrantedAuthority("ROLE_EMPLOYEE"),
            new SimpleGrantedAuthority("ROLE_HR_ADMIN"));

    @Test
    void noToken_is401_andNonHr_is403() throws Exception {
        mvc.perform(get("/api/payroll/policy")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/payroll/policy").with(BOB)).andExpect(status().isForbidden());
        mvc.perform(post("/api/payroll/overtime-pay").with(BOB).contentType(MediaType.APPLICATION_JSON)
                .content("{\"from\":\"2027-03-16\",\"to\":\"2027-04-15\",\"salaries\":[{\"employee\":\"3\",\"salary\":\"880\"}]}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(overtimePay);
    }

    @Test
    void hrReadsThePolicy() throws Exception {
        when(policies.get()).thenReturn(new PayrollPolicy());
        mvc.perform(get("/api/payroll/policy").with(HANA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.defaultWorkingDays").value(22))
                .andExpect(jsonPath("$.weekdayMultiplier").value(1.5));
    }

    @Test
    void workingDays_validated() throws Exception {
        mvc.perform(put("/api/payroll/working-days/2027/4").with(HANA).contentType(MediaType.APPLICATION_JSON)
                .content("{\"workingDays\":40}")).andExpect(status().isBadRequest());
        mvc.perform(put("/api/payroll/working-days/2027/4").with(HANA).contentType(MediaType.APPLICATION_JSON)
                .content("{\"workingDays\":21}")).andExpect(status().isOk());
        verify(workingDays).set(2027, 4, 21);
    }

    @Test
    void overtimePay_needsSalaries() throws Exception {
        mvc.perform(post("/api/payroll/overtime-pay").with(HANA).contentType(MediaType.APPLICATION_JSON)
                .content("{\"from\":\"2027-03-16\",\"to\":\"2027-04-15\",\"salaries\":[]}"))
                .andExpect(status().isBadRequest());
    }
}
