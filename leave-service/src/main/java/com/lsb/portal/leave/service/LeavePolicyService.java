package com.lsb.portal.leave.service;

import com.lsb.portal.leave.dto.HolidayRequest;
import com.lsb.portal.leave.dto.LeavePolicyDto;
import com.lsb.portal.leave.entity.Holiday;
import com.lsb.portal.leave.entity.LeavePolicy;
import com.lsb.portal.leave.entity.ProrationTier;
import com.lsb.portal.leave.entity.SeniorityBonus;
import com.lsb.portal.leave.exception.BadRequestException;
import com.lsb.portal.leave.exception.ConflictException;
import com.lsb.portal.leave.exception.NotFoundException;
import com.lsb.portal.leave.repository.HolidayRepository;
import com.lsb.portal.leave.repository.LeavePolicyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

// The company's leave rules (one row) and holiday calendar. HR_ADMIN changes them at runtime.
@Service
@Transactional
@RequiredArgsConstructor
public class LeavePolicyService {

    private final LeavePolicyRepository policies;
    private final HolidayRepository holidays;

    // Never null: if nobody saved a policy yet, the defaults are stored and returned
    public LeavePolicy get() {
        return policies.findById(LeavePolicy.ID).orElseGet(() -> policies.save(defaults()));
    }

    public LeavePolicy update(LeavePolicyDto dto) {
        if (dto.weekendDays().size() >= DayOfWeek.values().length) {
            throw new BadRequestException("At least one day of the week must be a working day");
        }
        LeavePolicy policy = get();
        policy.setWeekendDays(dto.weekendDays().isEmpty()
                ? EnumSet.noneOf(DayOfWeek.class)
                : EnumSet.copyOf(dto.weekendDays()));
        policy.setPartTimeAnnualDays(dto.partTimeAnnualDays());
        policy.setSeniorityBonuses(sorted(dto.seniorityBonuses(), Comparator.comparingInt(SeniorityBonus::minYears)));
        policy.setProrationTiers(sorted(dto.prorationTiers(), Comparator.comparingInt(ProrationTier::minWorkingDays)));
        policy.setAllowPastRequests(dto.allowPastRequests());
        return policy;
    }

    // ---------- holidays ----------

    @Transactional(readOnly = true)
    public List<Holiday> holidays(int year) {
        return holidays.findByDateBetweenOrderByDate(LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31));
    }

    public Holiday addHoliday(HolidayRequest request) {
        if (holidays.existsByDate(request.date())) {
            throw new ConflictException("There is already a holiday on " + request.date());
        }
        return holidays.save(new Holiday(request.date(), request.name()));
    }

    public void deleteHoliday(Long id) {
        if (!holidays.existsById(id)) {
            throw new NotFoundException("Holiday " + id + " not found");
        }
        holidays.deleteById(id);
    }

    // Defaults ported from bizweb HRMS: Sat/Sun off, part-time 12 days,
    // +1 day after 3 years, +2 after 7; mid-year hires earn 1.5 days per month with 21+ working days, 1 with 16+.
    public static LeavePolicy defaults() {
        LeavePolicy p = new LeavePolicy();
        p.setWeekendDays(EnumSet.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY));
        p.setPartTimeAnnualDays(12);
        p.setSeniorityBonuses(new ArrayList<>(List.of(new SeniorityBonus(3, 1), new SeniorityBonus(7, 2))));
        p.setProrationTiers(new ArrayList<>(List.of(new ProrationTier(16, 1), new ProrationTier(21, 1.5))));
        p.setAllowPastRequests(false);
        return p;
    }

    private static <T> List<T> sorted(List<T> items, Comparator<T> order) {
        return new ArrayList<>(items.stream().sorted(order).toList());
    }
}
