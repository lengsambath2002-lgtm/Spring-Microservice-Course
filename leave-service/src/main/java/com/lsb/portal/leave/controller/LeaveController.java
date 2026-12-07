package com.lsb.portal.leave.controller;

import com.lsb.portal.leave.dto.CreateLeaveRequest;
import com.lsb.portal.leave.dto.LeaveResponse;
import com.lsb.portal.leave.service.LeaveService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// The role (EMPLOYEE / MANAGER) is checked here with @PreAuthorize.
// The finer rule "only THIS employee's manager" needs data, so LeaveService checks it.
@RestController
@RequestMapping("/api/leaves")
@Tag(name = "Leave requests")
@RequiredArgsConstructor
public class LeaveController {

    private final LeaveService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('EMPLOYEE')")
    @Operation(summary = "Request leave (publishes LeaveRequested)")
    public LeaveResponse request(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateLeaveRequest request) {
        return service.request(jwt, request);
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('EMPLOYEE')")
    @Operation(summary = "My leave requests")
    public List<LeaveResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return service.myLeaves(jwt);
    }

    @GetMapping("/team")
    @PreAuthorize("hasRole('MANAGER')")
    @Operation(summary = "Pending requests from my team")
    public List<LeaveResponse> team() {
        return service.pendingForMyTeam();
    }

    @PutMapping("/{id}/approve")
    @PreAuthorize("hasRole('MANAGER')")
    @Operation(summary = "Approve (publishes LeaveDecided)")
    public LeaveResponse approve(@PathVariable Long id) {
        return service.approve(id);
    }

    @PutMapping("/{id}/reject")
    @PreAuthorize("hasRole('MANAGER')")
    @Operation(summary = "Reject (publishes LeaveDecided)")
    public LeaveResponse reject(@PathVariable Long id) {
        return service.reject(id);
    }

    @PutMapping("/{id}/cancel")
    @PreAuthorize("hasRole('EMPLOYEE')")
    @Operation(summary = "Cancel my own request while it is still PENDING")
    public LeaveResponse cancel(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return service.cancel(id, jwt);
    }
}
