package com.lsb.portal.employee.controller;

import com.lsb.portal.employee.dto.EmployeeRequest;
import com.lsb.portal.employee.dto.EmployeeResponse;
import com.lsb.portal.employee.service.EmployeeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

// HTTP only: read the request, call the service, choose the status code.
// Reading is open to every logged-in user; changing data needs the HR_ADMIN role (topic 17).
@RestController
@RequestMapping("/api/employees")
@Tag(name = "Employees")
@RequiredArgsConstructor
public class EmployeeController {

    private final EmployeeService service;

    @GetMapping
    @Operation(summary = "Employee directory with filters and paging, e.g. ?departmentId=1&name=ali&active=true&page=0&size=5")
    public Page<EmployeeResponse> search(@RequestParam(required = false) Long departmentId,
                                         @RequestParam(required = false) String name,
                                         @RequestParam(required = false) Boolean active,
                                         @PageableDefault(size = 20, sort = "lastName", direction = Sort.Direction.ASC)
                                         Pageable pageable) {
        return active == null
                ? service.search(departmentId, name, pageable)
                : service.search(departmentId, name, active, pageable);
    }

    @PutMapping("/{id}/deactivate")
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "Deactivate a leaver: kept for history, removed from approval lines (HR_ADMIN)")
    public EmployeeResponse deactivate(@PathVariable Long id) {
        return service.setActive(id, false);
    }

    @PutMapping("/{id}/activate")
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "Activate an employee again (HR_ADMIN)")
    public EmployeeResponse activate(@PathVariable Long id) {
        return service.setActive(id, true);
    }

    // Declared before /{id} for readability; Spring picks the literal path "me" over the {id} pattern anyway
    @GetMapping("/me")
    @Operation(summary = "The logged-in employee (found by the JWT 'sub' claim)")
    public EmployeeResponse me(@AuthenticationPrincipal Jwt jwt) {
        return service.findByKeycloakId(jwt.getSubject());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get one employee")
    public EmployeeResponse findById(@PathVariable Long id) {
        return service.findById(id);
    }

    @GetMapping("/{id}/manager")
    @Operation(summary = "Manager of the employee (used by leave-service)")
    public EmployeeResponse manager(@PathVariable Long id) {
        return service.findManager(id);
    }

    @PostMapping
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "Create an employee (HR_ADMIN)")
    public ResponseEntity<EmployeeResponse> create(@Valid @RequestBody EmployeeRequest request) {
        EmployeeResponse created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);    // 201 + Location header
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "Update an employee (HR_ADMIN)")
    public EmployeeResponse update(@PathVariable Long id, @Valid @RequestBody EmployeeRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "Delete an employee (HR_ADMIN)")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();                // 204
    }
}
