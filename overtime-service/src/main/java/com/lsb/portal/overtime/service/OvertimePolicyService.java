package com.lsb.portal.overtime.service;

import com.lsb.portal.overtime.dto.OvertimePolicyDto;
import com.lsb.portal.overtime.entity.OvertimePolicy;
import com.lsb.portal.overtime.exception.BadRequestException;
import com.lsb.portal.overtime.repository.OvertimeCategoryRepository;
import com.lsb.portal.overtime.repository.OvertimePolicyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneId;

@Service
@RequiredArgsConstructor
public class OvertimePolicyService {

    private final OvertimePolicyRepository repository;
    private final OvertimeCategoryRepository categories;
    private final Clock clock;

    @Transactional
    public OvertimePolicy get() {
        return repository.findById(OvertimePolicy.ID).orElseGet(() -> repository.save(new OvertimePolicy()));
    }

    @Transactional
    public OvertimePolicy update(OvertimePolicyDto dto) {
        ZoneId zone = zone(dto.timeZone());
        String category = dto.defaultCategoryCode().trim().toUpperCase();
        if (categories.findById(category).filter(c -> c.isActive()).isEmpty()) {
            throw new BadRequestException("Default category " + category + " does not exist or is not active");
        }
        OvertimePolicy p = get();
        p.setTimeZone(zone.getId());
        p.setMinMinutes(dto.minMinutes());
        p.setMaxDaysInPast(dto.maxDaysInPast());
        p.setMaxDaysInFuture(dto.maxDaysInFuture());
        p.setOneRequestPerDay(dto.oneRequestPerDay());
        p.setWeekdayMustStartAfterWorkEnd(dto.weekdayMustStartAfterWorkEnd());
        p.setApprovalLevels(dto.approvalLevels());
        p.setRequiresHrApproval(dto.requiresHrApproval());
        p.setCountPendingInLimit(dto.countPendingInLimit());
        p.setDefaultCategoryCode(category);
        return p;
    }

    public LocalDate today(OvertimePolicy p) {
        return LocalDate.now(clock.withZone(zone(p.getTimeZone())));
    }

    private static ZoneId zone(String id) {
        try {
            return ZoneId.of(id);
        } catch (DateTimeException e) {
            throw new BadRequestException("Unknown time zone '" + id + "', use e.g. Asia/Phnom_Penh");
        }
    }
}
