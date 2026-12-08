package com.lsb.portal.overtime.controller;

import com.lsb.portal.overtime.dto.CreateOvertimeRequest;
import com.lsb.portal.overtime.dto.DecisionRequest;
import com.lsb.portal.overtime.dto.HistoryResponse;
import com.lsb.portal.overtime.dto.OvertimeResponse;
import com.lsb.portal.overtime.dto.TimesRequest;
import com.lsb.portal.overtime.entity.OvertimeStatus;
import com.lsb.portal.overtime.service.OvertimePolicyService;
import com.lsb.portal.overtime.service.OvertimeService;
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

@RestController
@RequestMapping("/api/overtime")
@Tag(name = "Overtime requests")
@RequiredArgsConstructor
public class OvertimeController {

    private final OvertimeService service;
    private final OvertimePolicyService policies;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('EMPLOYEE')")
    @Operation(summary = "Request overtime (day type, limits and approvers are worked out)")
    public OvertimeResponse request(@Valid @RequestBody CreateOvertimeRequest request, @AuthenticationPrincipal Jwt jwt) {
        return service.request(request, jwt);
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('EMPLOYEE')")
    @Operation(summary = "My requests, default: this year")
    public List<OvertimeResponse> mine(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        LocalDate today = policies.today(policies.get());
        return service.mine(from == null ? today.withDayOfYear(1) : from, to == null ? today.plusYears(1) : to);
    }

    @GetMapping("/team")
    @PreAuthorize("hasRole('MANAGER')")
    @Operation(summary = "Requests waiting for MY decision")
    public List<OvertimeResponse> team() {
        return service.waitingForMe();
    }

    @GetMapping("/hr/pending")
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "Requests waiting for HR")
    public List<OvertimeResponse> hrPending() {
        return service.waitingForHr();
    }

    @GetMapping
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "All requests in a window, e.g. ?from=2027-01-01&to=2027-01-31&status=APPROVED")
    public List<OvertimeResponse> search(@RequestParam(required = false) OvertimeStatus status,
                                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.search(status, from, to);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public OvertimeResponse get(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt, Authentication auth) {
        return service.get(id, jwt, Roles.isHr(auth));
    }

    @GetMapping("/{id}/history")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public List<HistoryResponse> history(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt, Authentication auth) {
        return service.history(id, jwt, Roles.isHr(auth));
    }

    @PutMapping("/{id}/approve")
    @PreAuthorize("hasAnyRole('MANAGER', 'HR_ADMIN')")
    public OvertimeResponse approve(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt, Authentication auth,
                                    @Valid @RequestBody(required = false) DecisionRequest body) {
        return service.decide(id, jwt, Roles.isHr(auth), OvertimeStatus.APPROVED, body == null ? null : body.note());
    }

    @PutMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('MANAGER', 'HR_ADMIN')")
    public OvertimeResponse reject(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt, Authentication auth,
                                   @Valid @RequestBody(required = false) DecisionRequest body) {
        return service.decide(id, jwt, Roles.isHr(auth), OvertimeStatus.REJECTED, body == null ? null : body.note());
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
    public OvertimeResponse cancel(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return service.cancel(id, jwt);
    }

    @PutMapping("/{id}/times")
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "HR changes the hours of a pending or approved request")
    public OvertimeResponse changeTimes(@PathVariable Long id, @Valid @RequestBody TimesRequest request,
                                        @AuthenticationPrincipal Jwt jwt) {
        return service.changeTimes(id, request, jwt);
    }
}
