package com.lsb.portal.approval.service;

import com.lsb.portal.approval.dto.ApprovalSettingsDto;
import com.lsb.portal.approval.dto.RequestTypeRequest;
import com.lsb.portal.approval.entity.ApprovalSettings;
import com.lsb.portal.approval.entity.RequestType;
import com.lsb.portal.approval.exception.BadRequestException;
import com.lsb.portal.approval.exception.NotFoundException;
import com.lsb.portal.approval.repository.ApprovalSettingsRepository;
import com.lsb.portal.approval.repository.RequestTypeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class ApprovalSettingsService {

    private final ApprovalSettingsRepository settings;
    private final RequestTypeRepository types;

    @Transactional
    public ApprovalSettings get() {
        return settings.findById(ApprovalSettings.ID).orElseGet(() -> settings.save(new ApprovalSettings()));
    }

    @Transactional
    public ApprovalSettings update(ApprovalSettingsDto dto) {
        ApprovalSettings s = get();
        s.setMaxLevels(dto.maxLevels());
        s.setHrCanDecideAnyStage(dto.hrCanDecideAnyStage());
        return s;
    }

    @Transactional(readOnly = true)
    public List<RequestType> types() {
        return types.findAllByOrderByCode();
    }

    @Transactional(readOnly = true)
    public RequestType type(String code) {
        return types.findById(code.toUpperCase(Locale.ROOT))
                .orElseThrow(() -> new NotFoundException("Request type " + code + " not found"));
    }

    @Transactional(readOnly = true)
    public RequestType activeType(String code) {
        RequestType t = types.findById(code.toUpperCase(Locale.ROOT))
                .orElseThrow(() -> new BadRequestException("Unknown request type " + code));
        if (!t.isActive()) {
            throw new BadRequestException("Request type " + t.getCode() + " is switched off");
        }
        return t;
    }

    // Adds the type when it doesn't exist yet (then serviceName is required), else changes it.
    @Transactional
    public RequestType updateType(String code, RequestTypeRequest r) {
        String c = code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
        if (!c.matches("[A-Z][A-Z0-9_]{1,39}") || c.equals("ALL")) {
            throw new BadRequestException("A type code is 2-40 letters, digits or _ (and not ALL), e.g. BUSINESS_TRIP");
        }
        RequestType t = types.findById(c).orElse(null);
        if (t == null) {
            if (r.serviceName() == null || r.serviceName().isBlank()) {
                throw new BadRequestException("serviceName is required for a new request type");
            }
            t = types.save(new RequestType(c, r.name().trim(), r.serviceName(), blankToNull(r.checkPath())));
        } else {
            if (r.serviceName() != null && !r.serviceName().isBlank()) {
                t.setServiceName(r.serviceName());
            }
            if (r.checkPath() != null) {
                t.setCheckPath(blankToNull(r.checkPath()));
            }
        }
        t.setName(r.name().trim());
        t.setActive(r.active() == null || r.active());
        return t;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
