package com.lsb.portal.leave.service;

import com.lsb.portal.leave.dto.LeaveTypeRequest;
import com.lsb.portal.leave.entity.LeaveType;
import com.lsb.portal.leave.exception.BadRequestException;
import com.lsb.portal.leave.exception.NotFoundException;
import com.lsb.portal.leave.repository.LeaveTypeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

// Leave types are data, not code: HR_ADMIN creates and changes them at runtime.
// A type is never deleted (old requests point to it); it is deactivated instead.
@Service
@Transactional
@RequiredArgsConstructor
public class LeaveTypeService {

    private static final Pattern CODE = Pattern.compile("[A-Z][A-Z0-9_]{1,39}");

    private final LeaveTypeRepository types;

    @Transactional(readOnly = true)
    public List<LeaveType> list(boolean includeInactive) {
        return includeInactive ? types.findAllByOrderByCode() : types.findByActiveTrueOrderByCode();
    }

    @Transactional(readOnly = true)
    public LeaveType get(String code) {
        return types.findById(normalize(code))
                .orElseThrow(() -> new NotFoundException("Leave type " + code + " not found"));
    }

    // For a new request: the type must exist and be active
    @Transactional(readOnly = true)
    public LeaveType requireRequestable(String code) {
        LeaveType type = types.findById(normalize(code))
                .orElseThrow(() -> new BadRequestException("Unknown leave type " + code
                        + " (see GET /api/leaves/types)"));
        if (!type.isActive()) {
            throw new BadRequestException("Leave type " + type.getCode() + " is no longer available");
        }
        return type;
    }

    // Create the type, or change it if it already exists
    public LeaveType save(String code, LeaveTypeRequest request) {
        String normalized = normalize(code);
        if (!CODE.matcher(normalized).matches()) {
            throw new BadRequestException("Leave type code must be 2-40 letters, digits or _, e.g. ANNUAL_LEAVE");
        }
        if (request.minDaysPerRequest() != null && request.maxDaysPerRequest() != null
                && request.minDaysPerRequest() > request.maxDaysPerRequest()) {
            throw new BadRequestException("minDaysPerRequest can't be greater than maxDaysPerRequest");
        }
        if (request.approvalLevels() == 0 && !request.requiresHrApproval()) {
            throw new BadRequestException("A leave type needs at least one manager level or HR approval");
        }
        LeaveType type = types.findById(normalized).orElseGet(() -> new LeaveType(normalized, request.name()));
        type.setName(request.name());
        type.setDescription(request.description());
        type.setDefaultDays(request.defaultDays());
        type.setMinDaysPerRequest(request.minDaysPerRequest());
        type.setMaxDaysPerRequest(request.maxDaysPerRequest());
        type.setApprovalLevels(request.approvalLevels());
        type.setRequiresHrApproval(request.requiresHrApproval());
        type.setDeductsBalance(request.deductsBalance());
        type.setAnnualLeaveRules(request.annualLeaveRules());
        if (request.active() != null) {
            type.setActive(request.active());
        }
        return types.save(type);
    }

    public LeaveType deactivate(String code) {
        LeaveType type = get(code);
        type.setActive(false);
        return type;
    }

    private static String normalize(String code) {
        return code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
    }
}
