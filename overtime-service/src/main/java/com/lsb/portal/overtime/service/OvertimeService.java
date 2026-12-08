package com.lsb.portal.overtime.service;

import com.lsb.portal.overtime.dto.ApprovalSnapshot;
import com.lsb.portal.overtime.dto.CreateApprovalRequest;
import com.lsb.portal.overtime.dto.CreateOvertimeRequest;
import com.lsb.portal.overtime.dto.EmployeeDto;
import com.lsb.portal.overtime.dto.HistoryResponse;
import com.lsb.portal.overtime.dto.OvertimeResponse;
import com.lsb.portal.overtime.dto.TimesRequest;
import com.lsb.portal.overtime.entity.DayType;
import com.lsb.portal.overtime.entity.OvertimeCategory;
import com.lsb.portal.overtime.entity.OvertimeHistory;
import com.lsb.portal.overtime.entity.OvertimePolicy;
import com.lsb.portal.overtime.entity.OvertimeRequest;
import com.lsb.portal.overtime.entity.OvertimeStatus;
import com.lsb.portal.overtime.exception.BadRequestException;
import com.lsb.portal.overtime.exception.ConflictException;
import com.lsb.portal.overtime.exception.ForbiddenException;
import com.lsb.portal.overtime.exception.NotFoundException;
import com.lsb.portal.overtime.repository.OvertimeHistoryRepository;
import com.lsb.portal.overtime.repository.OvertimeRequestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Objects;
import java.util.Set;

// Overtime requests (bizweb OverTimeRequestService): request, approve level by level, HR changes.
// The approval itself runs in approval-service (approval lines, levels, HR); approve / reject are passed on to
// it and its answer is copied here (ApprovalSync). Before the final approval it asks /approval-check.
@Service
@RequiredArgsConstructor
public class OvertimeService {

    private static final Set<OvertimeStatus> ACTIVE = Set.of(OvertimeStatus.PENDING, OvertimeStatus.APPROVED);

    private final OvertimeRequestRepository repository;
    private final OvertimeHistoryRepository history;
    private final OvertimePolicyService policies;
    private final CategoryService categories;
    private final LimitService limits;
    private final EmployeeLookup employees;
    private final CalendarLookup calendars;
    private final ScheduleLookup schedules;
    private final ApprovalGateway approvals;
    private final ApprovalSync sync;

    // ---------- request ----------

    @Transactional
    public OvertimeResponse request(CreateOvertimeRequest r, Jwt caller) {
        EmployeeDto me = employees.me();
        if (!me.isActive()) {
            throw new ForbiddenException("Your employee profile is deactivated");
        }
        OvertimePolicy policy = policies.get();
        LocalDate today = policies.today(policy);
        if (r.date().isBefore(today.minusDays(policy.getMaxDaysInPast()))) {
            throw new BadRequestException("Overtime more than " + policy.getMaxDaysInPast() + " days ago can't be requested");
        }
        if (r.date().isAfter(today.plusDays(policy.getMaxDaysInFuture()))) {
            throw new BadRequestException("Overtime more than " + policy.getMaxDaysInFuture() + " days ahead can't be requested");
        }
        checkOrder(r.startTime(), r.endTime());

        DayType dayType = OvertimeRules.dayType(r.date(), calendars.calendar(r.date().getYear()));
        OvertimeCategory category = categories.categoryFor(me.id());
        OvertimeRequest ot = new OvertimeRequest();
        ot.setTimes(r.startTime().withNano(0), r.endTime().withNano(0));

        if (dayType == DayType.WEEKDAY && policy.isWeekdayMustStartAfterWorkEnd()) {
            LocalTime workEnd = schedules.myWorkEnd();
            if (ot.getStartTime().isBefore(workEnd)) {
                throw new BadRequestException("On a working day overtime starts after your work schedule ends (" + workEnd + ")");
            }
        }
        OvertimeRules.checkLength(ot.getMinutes(), dayType, category, policy, r.justification(), true);
        checkNoClash(me.id(), r.date(), ot, policy);

        YearMonth month = YearMonth.from(r.date());
        Set<OvertimeStatus> counted = policy.isCountPendingInLimit() ? ACTIVE : Set.of(OvertimeStatus.APPROVED);
        int used = limits.minutes(me.id(), month, counted, null);
        double limit = limits.limitHours(me.id(), month);
        if (used + ot.getMinutes() > limit * 60) {
            throw new BadRequestException(String.format(
                    "Monthly overtime limit reached for %s: %s h used%s, %s h requested, limit %s h",
                    month, OvertimeRules.hours(used / 60.0), policy.isCountPendingInLimit() ? " or pending" : "",
                    OvertimeRules.hours(ot.getMinutes() / 60.0), OvertimeRules.hours(limit)));
        }

        ot.setEmployeeKeycloakId(caller.getSubject());
        ot.setEmployeeId(me.id());
        ot.setEmployeeName(me.fullName());
        ot.setDate(r.date());
        ot.setDayType(dayType);
        ot.setCategoryCode(category.getCode());
        ot.setReason(r.reason().trim());
        ot.setJustification(r.justification() == null || r.justification().isBlank() ? null : r.justification().trim());
        ot.setHrApprovalRequired(policy.isRequiresHrApproval());
        OvertimeRequest saved = repository.save(ot);
        record(saved, null, "REQUESTED", caller, null);

        // approval-service works out the approvers (the line HR set for OVERTIME, or the manager chain)
        ApprovalSnapshot approval = approvals.create(new CreateApprovalRequest("OVERTIME", saved.getId(), me.id(),
                caller.getSubject(), policy.getApprovalLevels(), policy.isRequiresHrApproval(),
                "Overtime " + saved.getDate() + " " + saved.getStartTime() + "-" + saved.getEndTime()
                        + " (" + OvertimeRules.hours(saved.getMinutes() / 60.0) + " h)"));
        sync.applyTo(saved, approval);
        return OvertimeResponse.from(saved);
    }

    private static void checkOrder(LocalTime start, LocalTime end) {
        if (!end.isAfter(start)) {
            throw new BadRequestException("endTime must be after startTime (overtime across midnight: make two requests)");
        }
    }

    private void checkNoClash(Long employeeId, LocalDate date, OvertimeRequest ot, OvertimePolicy policy) {
        List<OvertimeRequest> sameDay = repository.findByEmployeeIdAndDateAndStatusIn(employeeId, date, ACTIVE).stream()
                .filter(o -> !Objects.equals(o.getId(), ot.getId()))
                .toList();
        if (policy.isOneRequestPerDay() && !sameDay.isEmpty()) {
            throw new ConflictException("You already have an overtime request on " + date);
        }
        sameDay.stream()
                .filter(o -> o.getStartTime().isBefore(ot.getEndTime()) && ot.getStartTime().isBefore(o.getEndTime()))
                .findFirst()
                .ifPresent(o -> {
                    throw new ConflictException("Overlaps your request " + o.getId() + " (" + o.getStartTime() + "-" + o.getEndTime() + ")");
                });
    }

    // ---------- read ----------

    @Transactional(readOnly = true)
    public List<OvertimeResponse> mine(LocalDate from, LocalDate to) {
        EmployeeDto me = employees.me();
        return repository.findByEmployeeIdAndDateBetweenOrderByDateDescStartTimeDesc(me.id(), from, to).stream()
                .map(OvertimeResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<OvertimeResponse> waitingForMe() {
        EmployeeDto me = employees.me();
        return repository.findByCurrentApproverIdAndStatusOrderByDate(me.id(), OvertimeStatus.PENDING).stream()
                .map(OvertimeResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<OvertimeResponse> waitingForHr() {
        return repository.findByAwaitingHrTrueAndStatusOrderByDate(OvertimeStatus.PENDING).stream()
                .map(OvertimeResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<OvertimeResponse> search(OvertimeStatus status, LocalDate from, LocalDate to) {
        return repository.findByDateBetweenOrderByDateDescStartTimeDesc(from, to).stream()
                .filter(r -> status == null || r.getStatus() == status)
                .map(OvertimeResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public OvertimeResponse get(Long id, Jwt caller, boolean isHr) {
        return OvertimeResponse.from(visible(id, caller, isHr));
    }

    @Transactional(readOnly = true)
    public List<HistoryResponse> history(Long id, Jwt caller, boolean isHr) {
        visible(id, caller, isHr);
        return history.findByRequestIdOrderByAtAscIdAsc(id).stream().map(HistoryResponse::from).toList();
    }

    // The owner, anyone in its approval line, or HR
    private OvertimeRequest visible(Long id, Jwt caller, boolean isHr) {
        OvertimeRequest r = getOrThrow(id);
        if (isHr || r.getEmployeeKeycloakId().equals(caller.getSubject())) {
            return r;
        }
        if (r.getApproverIds().contains(employees.me().id())) {
            return r;
        }
        throw new ForbiddenException("You can't see this overtime request");
    }

    // ---------- decide (approval-service decides; we copy the result) ----------

    // No transaction here: approval-service calls back /approval-check while it decides.
    public OvertimeResponse decide(Long id, Jwt caller, boolean isHr, OvertimeStatus decision, String note) {
        OvertimeRequest ot = getOrThrow(id);
        if (!ot.isPending()) {
            throw new ConflictException("This request is already " + ot.getStatus());
        }
        if (ot.getEmployeeKeycloakId().equals(caller.getSubject())) {
            throw new ForbiddenException("You can't approve or reject your own overtime");
        }
        if (ot.getApprovalId() == null) {
            throw new ConflictException("This request has no approval (made before approval-service): HR must cancel it");
        }
        ApprovalSnapshot result = decision == OvertimeStatus.APPROVED
                ? approvals.approve(ot.getApprovalId(), note)
                : approvals.reject(ot.getApprovalId(), note);
        return sync.apply(id, result)
                .orElseThrow(() -> new NotFoundException("Overtime request " + id + " not found"));
    }

    // Called by approval-service before the final approval: 204 fine, 409 no longer pending / over the limit
    @Transactional(readOnly = true)
    public void approvalCheck(Long id) {
        OvertimeRequest ot = getOrThrow(id);
        if (!ot.isPending()) {
            throw new ConflictException("This request is already " + ot.getStatus());
        }
        requireLimitStillFits(ot);
    }

    // Final approval: the approved hours of the month (without the pending ones) must still fit
    private void requireLimitStillFits(OvertimeRequest ot) {
        YearMonth month = YearMonth.from(ot.getDate());
        int approved = limits.minutes(ot.getEmployeeId(), month, Set.of(OvertimeStatus.APPROVED), ot.getId());
        double limit = limits.limitHours(ot.getEmployeeId(), month);
        if (approved + ot.getMinutes() > limit * 60) {
            throw new ConflictException(String.format(
                    "Approving would exceed the monthly limit of %s h (%s h already approved in %s)",
                    OvertimeRules.hours(limit), OvertimeRules.hours(approved / 60.0), month));
        }
    }

    @Transactional
    public OvertimeResponse cancel(Long id, Jwt caller) {
        OvertimeRequest ot = getOrThrow(id);
        if (!ot.getEmployeeKeycloakId().equals(caller.getSubject())) {
            throw new ForbiddenException("Only the employee who asked can cancel it");
        }
        if (!ot.isPending()) {
            throw new ConflictException("Only a PENDING request can be cancelled (this one is " + ot.getStatus() + ")");
        }
        ot.cancel();
        record(ot, OvertimeStatus.PENDING, "CANCELLED", caller, null);
        if (ot.getApprovalId() != null) {
            approvals.cancel(ot.getApprovalId());           // best effort, see ApprovalGateway.cancel
        }
        return OvertimeResponse.from(ot);
    }

    // HR changes the hours (bizweb updateOverTimeInfo): same length rules, no justification needed
    @Transactional
    public OvertimeResponse changeTimes(Long id, TimesRequest r, Jwt caller) {
        OvertimeRequest ot = getOrThrow(id);
        if (ot.getStatus() != OvertimeStatus.PENDING && ot.getStatus() != OvertimeStatus.APPROVED) {
            throw new ConflictException("A " + ot.getStatus() + " request can't be changed");
        }
        checkOrder(r.startTime(), r.endTime());
        String before = ot.getStartTime() + "-" + ot.getEndTime();
        OvertimeRequest probe = new OvertimeRequest();
        probe.setId(ot.getId());
        probe.setTimes(r.startTime().withNano(0), r.endTime().withNano(0));
        OvertimePolicy policy = policies.get();
        OvertimeRules.checkLength(probe.getMinutes(), ot.getDayType(), categories.categoryFor(ot.getEmployeeId()),
                policy, null, false);
        checkNoClash(ot.getEmployeeId(), ot.getDate(), probe, policy);     // the request itself is left out
        ot.setTimes(probe.getStartTime(), probe.getEndTime());
        if (ot.getStatus() == OvertimeStatus.APPROVED) {
            requireLimitStillFits(ot);
        }
        record(ot, ot.getStatus(), "TIMES_CHANGED", caller,
                before + " -> " + ot.getStartTime() + "-" + ot.getEndTime() + ": " + r.note().trim());
        return OvertimeResponse.from(ot);
    }

    private void record(OvertimeRequest ot, OvertimeStatus from, String action, Jwt caller, String note) {
        history.save(new OvertimeHistory(ot.getId(), from, ot.getStatus(), action,
                caller.getClaimAsString("preferred_username"), note));
    }

    private OvertimeRequest getOrThrow(Long id) {
        return repository.findById(id).orElseThrow(() -> new NotFoundException("Overtime request " + id + " not found"));
    }
}
