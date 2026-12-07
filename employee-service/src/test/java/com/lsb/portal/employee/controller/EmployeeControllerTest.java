package com.lsb.portal.employee.controller;

import com.lsb.portal.employee.config.SecurityConfig;
import com.lsb.portal.employee.dto.EmployeeResponse;
import com.lsb.portal.employee.exception.NotFoundException;
import com.lsb.portal.employee.service.EmployeeService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.security.core.GrantedAuthority;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Topic 5: @WebMvcTest starts only the web layer (controller + advice + security), the service is a mock.
// jwt() puts a fake, already-validated token in the request, so no Keycloak is needed.
@WebMvcTest(EmployeeController.class)
@Import(SecurityConfig.class)
class EmployeeControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    EmployeeService service;

    @MockitoBean
    JwtDecoder jwtDecoder;      // the resource server needs one; jwt() means it is never called

    static final EmployeeResponse ALICE = new EmployeeResponse(
            2L, "Alice", "Smith", "Alice Smith", "alice@lsb.com", "Engineer", null, 1L, 1L);

    static RequestPostProcessor as(String sub, String... roles) {
        return jwt().jwt(j -> j.subject(sub))
                .authorities(java.util.Arrays.stream(roles).map(r -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + r)).toList());
    }

    @Test
    void noToken_is401() throws Exception {
        mvc.perform(get("/api/employees")).andExpect(status().isUnauthorized());
    }

    @Test
    void directory_returnsAPage() throws Exception {
        when(service.search(eq(1L), eq(null), any())).thenReturn(new PageImpl<>(List.of(ALICE)));

        mvc.perform(get("/api/employees").param("departmentId", "1").with(as("kc-alice", "EMPLOYEE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].fullName").value("Alice Smith"))
                .andExpect(jsonPath("$.page.totalElements").value(1));
    }

    @Test
    void me_usesTheJwtSubject() throws Exception {
        when(service.findByKeycloakId("kc-alice")).thenReturn(ALICE);

        mvc.perform(get("/api/employees/me").with(as("kc-alice", "EMPLOYEE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("alice@lsb.com"));
    }

    @Test
    void unknownId_is404ProblemDetail() throws Exception {
        when(service.findById(99L)).thenThrow(new NotFoundException("Employee 99 not found"));

        mvc.perform(get("/api/employees/99").with(as("kc-alice", "EMPLOYEE")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Employee 99 not found"));
    }

    @Test
    void create_asEmployee_is403() throws Exception {
        mvc.perform(post("/api/employees").with(as("kc-alice", "EMPLOYEE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"New","lastName":"Person","email":"new@lsb.com"}"""))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test
    void create_asHrAdmin_is201() throws Exception {
        when(service.create(any())).thenReturn(ALICE);

        mvc.perform(post("/api/employees").with(as("kc-hana", "EMPLOYEE", "HR_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Alice","lastName":"Smith","email":"alice@lsb.com","departmentId":1}"""))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/employees/2"));
    }

    @Test
    void create_invalid_is400WithFieldErrors() throws Exception {
        mvc.perform(post("/api/employees").with(as("kc-hana", "HR_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"","lastName":"Smith","email":"not-an-email"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.firstName").exists())
                .andExpect(jsonPath("$.errors.email").exists());
    }
}
