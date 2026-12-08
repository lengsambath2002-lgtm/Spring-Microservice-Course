package com.lsb.portal.approval.controller;

import com.lsb.portal.approval.dto.ApprovalSettingsDto;
import com.lsb.portal.approval.dto.RequestTypeRequest;
import com.lsb.portal.approval.dto.RequestTypeResponse;
import com.lsb.portal.approval.service.ApprovalSettingsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/approvals")
@RequiredArgsConstructor
public class ApprovalSettingsController {

    private final ApprovalSettingsService settings;

    @GetMapping("/settings")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ApprovalSettingsDto settings() {
        return ApprovalSettingsDto.from(settings.get());
    }

    @PutMapping("/settings")
    @PreAuthorize("hasRole('HR_ADMIN')")
    public ApprovalSettingsDto update(@Valid @RequestBody ApprovalSettingsDto request) {
        return ApprovalSettingsDto.from(settings.update(request));
    }

    @GetMapping("/types")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public List<RequestTypeResponse> types() {
        return settings.types().stream().map(RequestTypeResponse::from).toList();
    }

    @PutMapping("/types/{code}")
    @PreAuthorize("hasRole('HR_ADMIN')")
    @io.swagger.v3.oas.annotations.Operation(summary = "Add a request type (e.g. BUSINESS_TRIP) or change one: name, on/off, owning service, check path")
    public RequestTypeResponse updateType(@PathVariable String code, @Valid @RequestBody RequestTypeRequest request) {
        return RequestTypeResponse.from(settings.updateType(code, request));
    }
}
