package com.lsb.portal.overtime.service;

import com.lsb.portal.overtime.dto.EmployeeDto;
import com.lsb.portal.overtime.dto.MonthSummary;
import com.lsb.portal.overtime.entity.MonthlyLimitOverride;
import com.lsb.portal.overtime.entity.OvertimeCategory;
import com.lsb.portal.overtime.entity.OvertimeRequest;
import com.lsb.portal.overtime.entity.OvertimeStatus;
import com.lsb.portal.overtime.exception.BadRequestException;
import com.lsb.portal.overtime.repository.MonthlyLimitOverrideRepository;
import com.lsb.portal.overtime.repository.OvertimeRequestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

// Monthly overtime limit = HR's override for that month, else the employee's category limit.
// Used hours are counted from the requests (bizweb's balance rows only held the limit, too).
@Service
@RequiredArgsConstructor
public class LimitService {

    private final MonthlyLimitOverrideRepository overrides;
    private final OvertimeRequestRepository requests;
    private final CategoryService categories;

    @Transactional(readOnly = true)
    public double limitHours(Long employeeId, YearMonth month) {
        return overrides.findByEmployeeIdAndYearAndMonth(employeeId, month.getYear(), month.getMonthValue())
                .map(MonthlyLimitOverride::getLimitHours)
                .orElseGet(() -> categories.categoryFor(employeeId).getMonthlyLimitHours());
    }

    // Minutes of the employee's requests with these statuses in that month, leaving out one request
    @Transactional(readOnly = true)
    public int minutes(Long employeeId, YearMonth month, Set<OvertimeStatus> statuses, Long excludeId) {
        return requests.findByEmployeeIdAndStatusInAndDateBetween(employeeId, statuses, month.atDay(1), month.atEndOfMonth())
                .stream()
                .filter(r -> !Objects.equals(r.getId(), excludeId))
                .mapToInt(OvertimeRequest::getMinutes)
                .sum();
    }

    @Transactional(readOnly = true)
    public MonthSummary summary(EmployeeDto e, YearMonth month) {
        OvertimeCategory category = categories.categoryFor(e.id());
        boolean overridden = overrides.findByEmployeeIdAndYearAndMonth(e.id(), month.getYear(), month.getMonthValue()).isPresent();
        double limit = limitHours(e.id(), month);
        double approved = minutes(e.id(), month, Set.of(OvertimeStatus.APPROVED), null) / 60.0;
        double pending = minutes(e.id(), month, Set.of(OvertimeStatus.PENDING), null) / 60.0;
        return new MonthSummary(e.id(), e.fullName(), month.getYear(), month.getMonthValue(), category.getCode(),
                limit, approved, pending, Math.max(0, limit - approved - pending), overridden);
    }

    @Transactional(readOnly = true)
    public List<MonthSummary> everyone(List<EmployeeDto> employees, YearMonth month) {
        List<MonthSummary> result = new ArrayList<>();
        for (EmployeeDto e : employees) {
            if (e.isActive()) {
                result.add(summary(e, month));
            }
        }
        return result;
    }

    @Transactional
    public void override(Long employeeId, YearMonth month, double hours, String hr) {
        MonthlyLimitOverride o = overrides.findByEmployeeIdAndYearAndMonth(employeeId, month.getYear(), month.getMonthValue())
                .orElseGet(() -> new MonthlyLimitOverride(employeeId, month.getYear(), month.getMonthValue()));
        o.setLimitHours(hours);
        o.setSetBy(hr);
        overrides.save(o);
    }

    @Transactional
    public void clearOverride(Long employeeId, YearMonth month) {
        overrides.findByEmployeeIdAndYearAndMonth(employeeId, month.getYear(), month.getMonthValue())
                .ifPresent(overrides::delete);
    }

    public static YearMonth month(int year, int month) {
        if (month < 1 || month > 12) {
            throw new BadRequestException("month must be 1-12");
        }
        return YearMonth.of(year, month);
    }
}
