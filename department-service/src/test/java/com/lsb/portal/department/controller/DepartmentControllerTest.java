package com.lsb.portal.department.controller;

import com.lsb.portal.department.config.SecurityConfig;
import com.lsb.portal.department.dto.DepartmentResponse;
import com.lsb.portal.department.exception.ConflictException;
import com.lsb.portal.department.service.DepartmentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Topic 5: web layer only (controller + GlobalExceptionHandler + security); the service is a Mockito mock.
@WebMvcTest(DepartmentController.class)
@Import(SecurityConfig.class)
class DepartmentControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    DepartmentService service;

    @MockitoBean
    JwtDecoder jwtDecoder;

    static final String IT_JSON = """
            {"code":"IT","name":"Information Technology","description":"Software"}""";

    @Test
    void list_needsAToken() throws Exception {
        mvc.perform(get("/api/departments")).andExpect(status().isUnauthorized());
    }

    @Test
    void list_asEmployee() throws Exception {
        when(service.findAll()).thenReturn(List.of(new DepartmentResponse(1L, "IT", "Information Technology", null)));

        mvc.perform(get("/api/departments").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_EMPLOYEE"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("IT"));
    }

    @Test
    void create_asEmployee_is403() throws Exception {
        mvc.perform(post("/api/departments").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_EMPLOYEE")))
                        .contentType(MediaType.APPLICATION_JSON).content(IT_JSON))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test
    void create_asHrAdmin_is201() throws Exception {
        when(service.create(any())).thenReturn(new DepartmentResponse(1L, "IT", "Information Technology", "Software"));

        mvc.perform(post("/api/departments").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_HR_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON).content(IT_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void create_duplicateCode_is409() throws Exception {
        when(service.create(any())).thenThrow(new ConflictException("Department code 'IT' already exists"));

        mvc.perform(post("/api/departments").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_HR_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON).content(IT_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Department code 'IT' already exists"));
    }

    @Test
    void create_blankName_is400() throws Exception {
        mvc.perform(post("/api/departments").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_HR_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"code":"IT","name":""}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists());
    }

    @Test
    void delete_asHrAdmin_is204() throws Exception {
        mvc.perform(delete("/api/departments/1").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_HR_ADMIN"))))
                .andExpect(status().isNoContent());
    }
}
