package com.lsb.portal.attendance.controller;

import com.lsb.portal.attendance.config.SecurityConfig;
import com.lsb.portal.attendance.entity.AttendancePolicy;
import com.lsb.portal.attendance.service.AttendanceExceptionService;
import com.lsb.portal.attendance.service.AttendancePolicyService;
import com.lsb.portal.attendance.service.OfficeLocationService;
import com.lsb.portal.attendance.service.WorkScheduleService;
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
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Everyone reads the attendance rules; only HR_ADMIN changes them.
@WebMvcTest(AttendanceSettingsController.class)
@Import(SecurityConfig.class)
class AttendanceSettingsControllerTest {

    @Autowired MockMvc mvc;

    @MockitoBean AttendancePolicyService policies;
    @MockitoBean WorkScheduleService schedules;
    @MockitoBean OfficeLocationService locations;
    @MockitoBean AttendanceExceptionService exceptions;
    @MockitoBean JwtDecoder jwtDecoder;

    static final RequestPostProcessor ALICE = jwt().authorities(new SimpleGrantedAuthority("ROLE_EMPLOYEE"));
    static final RequestPostProcessor HANA = jwt()
            .authorities(new SimpleGrantedAuthority("ROLE_EMPLOYEE"), new SimpleGrantedAuthority("ROLE_HR_ADMIN"));

    static final String POLICY = """
            {"timeZone":"Asia/Phnom_Penh","lateGraceMinutes":5,"checkOutCountsFrom":"12:00:00",
             "minFullTimeHours":8,"minPartTimeHours":4,"requireRegisteredDevice":true,"autoApproveFirstDevice":true,
             "allowMultipleDevices":false,"requireLocation":true,"iosExtraMeters":40,"otherExtraMeters":0}""";

    @Test
    void noToken_is401() throws Exception {
        mvc.perform(get("/api/attendance/policy")).andExpect(status().isUnauthorized());
    }

    @Test
    void employees_readThePolicy_withoutTheScanKey() throws Exception {
        AttendancePolicy p = new AttendancePolicy();
        p.setScanKeyHash("$2a$10$secret");
        when(policies.get()).thenReturn(p);

        mvc.perform(get("/api/attendance/policy").with(ALICE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lateGraceMinutes").value(1))
                .andExpect(jsonPath("$.scanKeySet").value(true))
                .andExpect(jsonPath("$.scanKeyHash").doesNotExist());
    }

    @Test
    void employees_cantChangeThePolicy() throws Exception {
        mvc.perform(put("/api/attendance/policy").with(ALICE).contentType(MediaType.APPLICATION_JSON).content(POLICY))
                .andExpect(status().isForbidden());
        verifyNoInteractions(policies);
    }

    @Test
    void hr_changesThePolicy() throws Exception {
        AttendancePolicy p = new AttendancePolicy();
        p.setLateGraceMinutes(5);
        when(policies.update(any())).thenReturn(p);

        mvc.perform(put("/api/attendance/policy").with(HANA).contentType(MediaType.APPLICATION_JSON).content(POLICY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lateGraceMinutes").value(5));
    }

    @Test
    void invalidLocation_is400() throws Exception {
        mvc.perform(post("/api/attendance/locations").with(HANA).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"HQ\",\"latitude\":120,\"longitude\":104.9,\"radiusMeters\":100}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.latitude").exists());
    }

    @Test
    void employees_cantAddLocations() throws Exception {
        mvc.perform(post("/api/attendance/locations").with(ALICE).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"HQ\",\"latitude\":11.5,\"longitude\":104.9,\"radiusMeters\":100}"))
                .andExpect(status().isForbidden());
    }
}
