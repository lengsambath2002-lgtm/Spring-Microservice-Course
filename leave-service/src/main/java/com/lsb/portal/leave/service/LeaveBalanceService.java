package com.lsb.portal.leave.service;

import com.lsb.portal.leave.dto.BalanceResponse;
import com.lsb.portal.leave.dto.EmployeeDto;
import com.lsb.portal.leave.entity.LeaveBalance;
import com.lsb.portal.leave.entity.LeavePolicy;
import com.lsb.portal.leave.entity.LeaveRequest;
import com.lsb.portal.leave.entity.LeaveStatus;
import com.lsb.portal.leave.entity.LeaveType;
import com.lsb.portal.leave.entity.ProrationTier;
import com.lsb.portal.leave.entity.SeniorityBonus;
import com.lsb.portal.leave.repository.LeaveBalanceRepository;
import com.lsb.portal.leave.repository.LeaveRequestRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

// Leave balances (ported from bizweb HRMS LeaveBalanceService).
//
//   entitled  = a stored LeaveBalance row (set by HR or by "initialize"), or else calculated on the fly
//   used      = working days of APPROVED requests that start in the year
//   pending   = working days of PENDING requests that start in the year
//   remaining = entitled - used - pending
//
// Annual leave rules (all numbers come from LeavePolicy, so HR can change them):
//   - part-time staff (employee-service workType): a fixed number of days
//   - hired before the year: defaultDays + the seniority bonus (e.g. +1 after 3 years, +2 after 7)
//   - hired during the year: earned month by month (e.g. 1.5 days for a month with 21+ working days)
//   - hired after the year: 0
// bizweb counted the days an employee actually scanned in; until attendance-service exists
// we count the scheduled working days (weekends and holidays excluded) since the hire date.
@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class LeaveBalanceService {

    private static final Set<LeaveStatus> USED = Set.of(LeaveStatus.APPROVED);
    private static final Set<LeaveStatus> PENDING = Set.of(LeaveStatus.PENDING);

    private final LeaveBalanceRepository balances;
    private final LeaveRequestRepository requests;
    private final LeaveTypeService types;
    private final LeavePolicyService policies;
    private final WorkCalendar calendar;
    private final EmployeeLookup employees;

    // ---------- read ----------

    @Transactional(readOnly = true)
    public List<BalanceResponse> summary(EmployeeDto employee, int year) {
        LeavePolicy policy = policies.get();
        return types.list(false).stream()
                .map(type -> line(employee, type, year, policy))
                .toList();
    }

    // Every employee's balance for a year (HR)
    @Transactional(readOnly = true)
    public List<BalanceResponse> everyone(int year) {
        LeavePolicy policy = policies.get();
        List<LeaveType> active = types.list(false);
        List<BalanceResponse> result = new ArrayList<>();
        for (EmployeeDto employee : employees.all()) {
            active.forEach(type -> result.add(line(employee, type, year, policy)));
        }
        return result;
    }

    // Days still free for a new request (null = no limit for this type)
    @Transactional(readOnly = true)
    public Double remaining(EmployeeDto employee, LeaveType type, int year) {
        return line(employee, type, year, policies.get()).remaining();
    }

    // Days still free if we ignore the pending requests (used when a request is finally approved)
    @Transactional(readOnly = true)
    public Double availableIgnoringPending(EmployeeDto employee, LeaveType type, int year) {
        if (!type.isDeductsBalance()) {
            return null;
        }
        double entitled = entitled(employee, type, year, policies.get());
        return entitled - sum(employee.id(), type, year, USED);
    }

    private BalanceResponse line(EmployeeDto employee, LeaveType type, int year, LeavePolicy policy) {
        double used = sum(employee.id(), type, year, USED);
        double pending = sum(employee.id(), type, year, PENDING);
        if (!type.isDeductsBalance()) {
            return new BalanceResponse(employee.id(), year, type.getCode(), type.getName(), null, used, pending, null, false);
        }
        Optional<LeaveBalance> stored = balances.findByEmployeeIdAndLeaveTypeCodeAndYear(employee.id(), type.getCode(), year);
        double entitled = stored.map(LeaveBalance::getEntitledDays)
                .orElseGet(() -> calculate(type, policy, employee, year));
        boolean manual = stored.map(LeaveBalance::isManuallySet).orElse(false);
        return new BalanceResponse(employee.id(), year, type.getCode(), type.getName(),
                entitled, used, pending, entitled - used - pending, manual);
    }

    private double entitled(EmployeeDto employee, LeaveType type, int year, LeavePolicy policy) {
        return balances.findByEmployeeIdAndLeaveTypeCodeAndYear(employee.id(), type.getCode(), year)
                .map(LeaveBalance::getEntitledDays)
                .orElseGet(() -> calculate(type, policy, employee, year));
    }

    private double sum(Long employeeId, LeaveType type, int year, Set<LeaveStatus> statuses) {
        if (employeeId == null) {
            return 0;
        }
        return requests.findForBalance(employeeId, type.getCode(), statuses,
                        LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31)).stream()
                .map(LeaveRequest::getDays)
                .filter(d -> d != null)
                .mapToDouble(Double::doubleValue)
                .sum();
    }

    // ---------- the entitlement rules ----------

    double calculate(LeaveType type, LeavePolicy policy, EmployeeDto employee, int year) {
        if (!type.isAnnualLeaveRules()) {
            return type.getDefaultDays();
        }
        if (employee.isPartTime()) {
            return policy.getPartTimeAnnualDays();          // fixed, no seniority bonus or proration
        }
        LocalDate hireDate = employee.hireDate();
        if (hireDate == null || hireDate.getYear() < year) {
            int yearsOfService = hireDate == null ? 0 : year - hireDate.getYear();
            return type.getDefaultDays() + seniorityBonus(policy, yearsOfService);
        }
        if (hireDate.getYear() > year) {
            return 0;
        }
        return prorated(policy, hireDate, year);
    }

    private static double seniorityBonus(LeavePolicy policy, int yearsOfService) {
        return policy.getSeniorityBonuses().stream()
                .filter(b -> yearsOfService >= b.minYears())
                .mapToDouble(SeniorityBonus::bonusDays)
                .max()
                .orElse(0);
    }

    // Hired during the year: every month from the hire month to December earns days by the tiers
    private double prorated(LeavePolicy policy, LocalDate hireDate, int year) {
        WorkCalendar.Days days = calendar.between(hireDate, LocalDate.of(year, 12, 31));
        double total = 0;
        for (YearMonth month = YearMonth.from(hireDate); month.getYear() == year; month = month.plusMonths(1)) {
            LocalDate from = month.equals(YearMonth.from(hireDate)) ? hireDate : month.atDay(1);
            int worked = days.workingDays(from, month.atEndOfMonth());
            total += policy.getProrationTiers().stream()
                    .filter(t -> worked >= t.minWorkingDays())
                    .mapToDouble(ProrationTier::days)
                    .max()
                    .orElse(0);
        }
        return total;
    }

    // ---------- HR actions ----------

    // Store the calculated entitlement for every employee and every limited leave type.
    // Rows HR set by hand are kept. Running it again is safe (it recalculates the rest).
    public int initialize(int year) {
        LeavePolicy policy = policies.get();
        List<LeaveType> limited = types.list(false).stream().filter(LeaveType::isDeductsBalance).toList();
        int written = 0;
        for (EmployeeDto employee : employees.all()) {
            for (LeaveType type : limited) {
                double days = calculate(type, policy, employee, year);
                LeaveBalance row = balances.findByEmployeeIdAndLeaveTypeCodeAndYear(employee.id(), type.getCode(), year)
                        .orElseGet(() -> new LeaveBalance(employee.id(), type.getCode(), year, days));
                if (!row.isManuallySet()) {
                    row.setEntitledDays(days);
                    balances.save(row);
                    written++;
                }
            }
        }
        log.info("Initialized {} leave balances for {}", written, year);
        return written;
    }

    public LeaveBalance override(Long employeeId, String typeCode, int year, double entitledDays) {
        LeaveType type = types.get(typeCode);
        LeaveBalance row = balances.findByEmployeeIdAndLeaveTypeCodeAndYear(employeeId, type.getCode(), year)
                .orElseGet(() -> new LeaveBalance(employeeId, type.getCode(), year, entitledDays));
        row.setEntitledDays(entitledDays);
        row.setManuallySet(true);
        return balances.save(row);
    }

    // Forget the stored balances of a year: they are calculated on the fly again
    public long reset(int year) {
        return balances.deleteByYear(year);
    }
}
