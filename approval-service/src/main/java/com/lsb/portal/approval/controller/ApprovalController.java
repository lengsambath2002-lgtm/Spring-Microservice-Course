package com.lsb.portal.approval.controller;

import com.lsb.portal.approval.dto.ApprovalResponse;
import com.lsb.portal.approval.dto.CreateApprovalRequest;
import com.lsb.portal.approval.dto.DecisionRequest;
import com.lsb.portal.approval.entity.ApprovalStatus;
import com.lsb.portal.approval.service.ApprovalService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/approvals")
@Tag(name = "Approvals")
@RequiredArgsConstructor
public class ApprovalController {

    private final ApprovalService service;

    @PostMapping
    @PreAuthorize("hasRole('EMPLOYEE')")
    @Operation(summary = "Start the approval of a request (called by the owning service; same request again = same approval)")
    public ResponseEntity<ApprovalResponse> create(@Valid @RequestBody CreateApprovalRequest request,
                                                   @AuthenticationPrincipal Jwt jwt, Authentication auth) {
        ApprovalResponse a = service.create(request, jwt, Roles.has(auth, "MANAGER") || Roles.isHr(auth));
        return ResponseEntity.status(HttpStatus.CREATED).body(a);
    }

    @GetMapping("/inbox")
    @PreAuthorize("hasAnyRole('MANAGER', 'HR_ADMIN')")
    @Operation(summary = "Everything waiting for MY decision, all request types")
    public List<ApprovalResponse> inbox() {
        return service.inbox();
    }

    @GetMapping("/hr/pending")
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "Waiting for HR (?all=true: every pending approval)")
    public List<ApprovalResponse> hrQueue(@RequestParam(defaultValue = "false") boolean all) {
        return service.hrQueue(all);
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('EMPLOYEE')")
    @Operation(summary = "The approvals of my own requests")
    public List<ApprovalResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return service.mine(jwt);
    }

    @GetMapping("/by-reference")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ApprovalResponse byReference(@RequestParam String type, @RequestParam Long referenceId,
                                        @AuthenticationPrincipal Jwt jwt, Authentication auth) {
        return service.byReference(type, referenceId, jwt, Roles.isHr(auth));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ApprovalResponse get(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt, Authentication auth) {
        return service.get(id, jwt, Roles.isHr(auth));
    }

    @PutMapping("/{id}/approve")
    @PreAuthorize("hasAnyRole('MANAGER', 'HR_ADMIN')")
    @Operation(summary = "Approve at my level (or as HR); the final approval asks the owning service first")
    public ApprovalResponse approve(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt, Authentication auth,
                                    @Valid @RequestBody(required = false) DecisionRequest body) {
        return service.decide(id, jwt, Roles.isHr(auth), ApprovalStatus.APPROVED, body == null ? null : body.note());
    }

    @PutMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('MANAGER', 'HR_ADMIN')")
    public ApprovalResponse reject(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt, Authentication auth,
                                   @Valid @RequestBody(required = false) DecisionRequest body) {
        return service.decide(id, jwt, Roles.isHr(auth), ApprovalStatus.REJECTED, body == null ? null : body.note());
    }

    @PutMapping("/{id}/cancel")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ApprovalResponse cancel(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return service.cancel(id, jwt);
    }
}
