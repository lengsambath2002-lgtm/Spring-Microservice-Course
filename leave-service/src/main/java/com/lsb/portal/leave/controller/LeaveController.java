package com.lsb.portal.leave.controller;

import com.lsb.portal.leave.dto.CreateLeaveRequest;
import com.lsb.portal.leave.dto.DecisionRequest;
import com.lsb.portal.leave.dto.LeaveHistoryResponse;
import com.lsb.portal.leave.dto.LeaveResponse;
import com.lsb.portal.leave.entity.LeaveStatus;
import com.lsb.portal.leave.service.LeaveService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

// The role (EMPLOYEE / MANAGER / HR_ADMIN) is checked here with @PreAuthorize.
// The finer rules ("is it THIS manager's turn?") need data, so LeaveService checks them.
@RestController
@RequestMapping("/api/leaves")
@Tag(name = "Leave requests")
@RequiredArgsConstructor
public class LeaveController {

    private final LeaveService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('EMPLOYEE')")
    @Operation(summary = "Request leave (publishes LeaveRequested to the first approver)")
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
    @Operation(summary = "Requests waiting for MY decision (I am the approver at their current level)")
    public List<LeaveResponse> team() {
        return service.pendingForMyTeam();
    }

    @GetMapping("/hr/pending")
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "Requests that every manager approved and that now wait for HR")
    public List<LeaveResponse> awaitingHr() {
        return service.awaitingHr();
    }

    @GetMapping
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "All requests touching a date window, e.g. ?from=2027-01-01&to=2027-12-31&status=PENDING")
    public List<LeaveResponse> search(
            @RequestParam(required = false) LeaveStatus status,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.search(status, from, to);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('EMPLOYEE')")
    @Operation(summary = "One request (owner, its approvers or HR)")
    public LeaveResponse get(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt, Authentication auth) {
        return service.get(id, jwt, Roles.isHr(auth));
    }

    @GetMapping("/{id}/history")
    @PreAuthorize("hasRole('EMPLOYEE')")
    @Operation(summary = "Audit trail of one request: every status change, who and when")
    public List<LeaveHistoryResponse> history(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt,
                                              Authentication auth) {
        return service.history(id, jwt, Roles.isHr(auth));
    }

    @PutMapping("/{id}/approve")
    @PreAuthorize("hasAnyRole('MANAGER', 'HR_ADMIN')")
    @Operation(summary = "Approve at my level (passed on to approval-service); the last level (or HR) makes it APPROVED")
    public LeaveResponse approve(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt, Authentication auth,
                                 @Valid @RequestBody(required = false) DecisionRequest body) {
        return service.approve(id, jwt, Roles.isHr(auth), note(body));
    }

    @PutMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('MANAGER', 'HR_ADMIN')")
    @Operation(summary = "Reject (publishes LeaveDecided)")
    public LeaveResponse reject(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt, Authentication auth,
                                @Valid @RequestBody(required = false) DecisionRequest body) {
        return service.reject(id, jwt, Roles.isHr(auth), note(body));
    }

    @GetMapping("/{id}/approval-check")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('MANAGER', 'HR_ADMIN')")
    @Operation(summary = "Called by approval-service before the final approval: 204 still approvable, 409 not any more")
    public void approvalCheck(@PathVariable Long id) {
        service.approvalCheck(id);
    }

    @PutMapping("/{id}/cancel")
    @PreAuthorize("hasRole('EMPLOYEE')")
    @Operation(summary = "Cancel my own request while it is still PENDING")
    public LeaveResponse cancel(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return service.cancel(id, jwt);
    }

    private static String note(DecisionRequest body) {
        return body == null ? null : body.note();
    }
}
