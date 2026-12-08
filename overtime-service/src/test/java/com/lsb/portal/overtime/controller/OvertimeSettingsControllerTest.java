package com.lsb.portal.overtime.controller;

import com.lsb.portal.overtime.config.SecurityConfig;
import com.lsb.portal.overtime.entity.OvertimeCategory;
import com.lsb.portal.overtime.service.CategoryService;
import com.lsb.portal.overtime.service.EmployeeLookup;
import com.lsb.portal.overtime.service.LimitService;
import com.lsb.portal.overtime.service.OvertimePolicyService;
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

@WebMvcTest(OvertimeSettingsController.class)
@Import(SecurityConfig.class)
class OvertimeSettingsControllerTest {

    @Autowired MockMvc mvc;

    @MockitoBean OvertimePolicyService policies;
    @MockitoBean CategoryService categories;
    @MockitoBean LimitService limits;
    @MockitoBean EmployeeLookup employees;
    @MockitoBean JwtDecoder jwtDecoder;

    static final RequestPostProcessor ALICE = jwt().authorities(new SimpleGrantedAuthority("ROLE_EMPLOYEE"));
    static final RequestPostProcessor HANA = jwt()
            .authorities(new SimpleGrantedAuthority("ROLE_EMPLOYEE"), new SimpleGrantedAuthority("ROLE_HR_ADMIN"));

    static final String CATEGORY = """
            {"name":"Designers","monthlyLimitHours":20,"maxWeekdayHours":3,"justificationAfterWeekdayHours":2,
             "maxWeekendHours":6,"maxHolidayHours":6}""";

    @Test
    void noToken_is401() throws Exception {
        mvc.perform(get("/api/overtime/categories")).andExpect(status().isUnauthorized());
    }

    @Test
    void employees_readTheCategories() throws Exception {
        when(categories.list(false)).thenReturn(List.of(new OvertimeCategory("SW", "Software", 40, 3, 2.0, 6, 6)));
        mvc.perform(get("/api/overtime/categories").with(ALICE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].monthlyLimitHours").value(40));
    }

    @Test
    void employees_cantChangeCategories() throws Exception {
        mvc.perform(put("/api/overtime/categories/DESIGN").with(ALICE).contentType(MediaType.APPLICATION_JSON).content(CATEGORY))
                .andExpect(status().isForbidden());
        verifyNoInteractions(categories);
    }

    @Test
    void hr_createsACategory() throws Exception {
        when(categories.save(eq("DESIGN"), any())).thenReturn(new OvertimeCategory("DESIGN", "Designers", 20, 3, 2.0, 6, 6));
        mvc.perform(put("/api/overtime/categories/DESIGN").with(HANA).contentType(MediaType.APPLICATION_JSON).content(CATEGORY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("DESIGN"));
    }

    @Test
    void negativeLimit_is400() throws Exception {
        mvc.perform(put("/api/overtime/limits/3/2027/3").with(HANA).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"limitHours\":-1}"))
                .andExpect(status().isBadRequest());
    }
}
