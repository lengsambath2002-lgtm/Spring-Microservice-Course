package com.lsb.portal.leave.service;

import com.lsb.portal.leave.dto.ApprovalSnapshot;
import com.lsb.portal.leave.dto.CreateApprovalRequest;
import com.lsb.portal.leave.dto.CreateLeaveRequest;
import com.lsb.portal.leave.dto.EmployeeDto;
import com.lsb.portal.leave.dto.LeaveHistoryResponse;
import com.lsb.portal.leave.dto.LeaveResponse;
import com.lsb.portal.leave.entity.LeaveHistory;
import com.lsb.portal.leave.entity.LeavePolicy;
import com.lsb.portal.leave.entity.LeaveRequest;
import com.lsb.portal.leave.entity.LeaveStatus;
import com.lsb.portal.leave.entity.LeaveType;
import com.lsb.portal.leave.entity.Shift;
import com.lsb.portal.leave.exception.BadRequestException;
import com.lsb.portal.leave.exception.ConflictException;
import com.lsb.portal.leave.exception.ForbiddenException;
import com.lsb.portal.leave.exception.NotFoundException;
import com.lsb.portal.leave.exception.ServiceUnavailableException;
import com.lsb.portal.leave.repository.LeaveHistoryRepository;
import com.lsb.portal.leave.repository.LeaveRequestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

// Business rules for leave requests (docs/Mini-Project-Company-Portal.md §5, plus the rules ported
// from bizweb HRMS). Every number below comes from data HR can change: LeaveType and LeavePolicy.
//
// Request:
//  - the end is not before the start (half days: MORNING / AFTERNOON)                 → 400
//  - no start in the past, unless the policy allows it                                → 400
//  - start and end are working days (not a weekend or a holiday)                      → 400
//  - min / max days per request of the leave type                                     → 400
//  - enough balance left (entitled - used - pending) for types with a yearly limit    → 400
//  - no overlap (same half day) with the employee's other PENDING / APPROVED leave    → 409
// Approval: approval-service owns the approval lines and the approve / reject workflow (every request type).
// We start an approval for each leave (levels = the type's approvalLevels, HR if the type requires it),
// pass approve / reject on to it, and keep a copy of its state on the leave (ApprovalSync), so reads and
// the response shape stay here. Before the final approval approval-service asks /approval-check whether
// the balance still fits. Nobody decides on their own leave. Only the owner cancels, and only while PENDING.
@Service
@Transactional
@RequiredArgsConstructor
public class LeaveService {

    private final LeaveRequestRepository repository;
    private final LeaveHistoryRepository history;
    private final EmployeeLookup employees;
    private final ApprovalGateway approvals;
    private final ApprovalSync sync;
    private final LeaveTypeService types;
    private final LeaveBalanceService balances;
    private final LeavePolicyService policies;
    private final WorkCalendar calendar;
    private final Clock clock;

    // ---------- request ----------

    public LeaveResponse request(Jwt caller, CreateLeaveRequest dto) {
        LeaveType type = types.requireRequestable(dto.type());
        LocalDate start = dto.startDate();
        LocalDate end = dto.endDate();
        Shift startShift = dto.startShiftOrDefault();
        Shift endShift = dto.endShiftOrDefault();

        if (WorkCalendar.halfIndex(end, endShift) < WorkCalendar.halfIndex(start, startShift)) {
            throw new BadRequestException("The leave must end after it starts (endDate / endShift)");
        }
        LeavePolicy policy = policies.get();
        if (!policy.isAllowPastRequests() && start.isBefore(LocalDate.now(clock))) {
            throw new BadRequestException("A leave request can't start in the past");
        }
        WorkCalendar.Days days = calendar.between(start, end);
        if (!days.isWorkingDay(start)) {
            throw new BadRequestException("startDate " + start + " is a weekend or a holiday");
        }
        if (!days.isWorkingDay(end)) {
            throw new BadRequestException("endDate " + end + " is a weekend or a holiday");
        }
        double leaveDays = days.leaveDays(start, startShift, end, endShift);
        checkLimits(type, leaveDays);

        boolean overlap = repository.findActiveTouching(caller.getSubject(), start, end).stream()
                .anyMatch(other -> WorkCalendar.overlaps(start, startShift, end, endShift,
                        other.getStartDate(), other.getStartShift(), other.getEndDate(), other.getEndShift()));
        if (overlap) {
            throw new ConflictException("You already have a leave request in these dates");
        }

        // Sync call (Feign) through the circuit breaker; unknown() if employee-service is down
        EmployeeDto me = employees.me();
        if (me.isKnown() && type.isDeductsBalance()) {
            Double remaining = balances.remaining(me, type, start.getYear());
            if (remaining != null && leaveDays > remaining) {
                throw new BadRequestException("Not enough " + type.getName() + " left for " + start.getYear()
                        + ": " + remaining + " day(s) remaining, " + leaveDays + " requested");
            }
        }

        LeaveRequest leave = new LeaveRequest(caller.getSubject(), type.getCode(), start, startShift, end, endShift,
                dto.reason());
        leave.setDays(leaveDays);
        leave.setEmployeeId(me.id());
        leave.setEmployeeName(me.isKnown() ? me.fullName() : caller.getClaimAsString("name"));
        leave.setEmployeeEmail(me.isKnown() ? me.email() : caller.getClaimAsString("email"));

        leave.setHrApprovalRequired(type.isRequiresHrApproval());
        LeaveRequest saved = repository.save(leave);
        record(saved, null, "REQUESTED", caller, null);

        // Sync call to approval-service; if it is down, the approval is started later (WAITING_APPROVER_LOOKUP).
        // Async (RabbitMQ): notification-service tells the first approver (ApprovalSync)
        if (me.isKnown()) {
            startApproval(saved, type);
        }
        return LeaveResponse.from(saved);
    }

    private static void checkLimits(LeaveType type, double leaveDays) {
        if (leaveDays <= 0) {
            throw new BadRequestException("The leave has no working days (only weekends / holidays)");
        }
        if (type.getMinDaysPerRequest() != null && leaveDays < type.getMinDaysPerRequest()) {
            throw new BadRequestException(type.getName() + " must be at least " + type.getMinDaysPerRequest()
                    + " day(s), this request is " + leaveDays);
        }
        if (type.getMaxDaysPerRequest() != null && leaveDays > type.getMaxDaysPerRequest()) {
            throw new BadRequestException(type.getName() + " can't be more than " + type.getMaxDaysPerRequest()
                    + " day(s), this request is " + leaveDays);
        }
    }

    // Starts the leave's approval in approval-service and copies it here (inside the caller's transaction).
    // Nothing happens when approval-service is down: tried again later.
    private void startApproval(LeaveRequest leave, LeaveType type) {
        String summary = type.getName() + " " + leave.getStartDate() + " to " + leave.getEndDate()
                + " (" + leave.getDays() + " day(s))";
        approvals.create(new CreateApprovalRequest("LEAVE", leave.getId(), leave.getEmployeeId(),
                        leave.getEmployeeKeycloakId(), type.getApprovalLevels(), leave.isHrApprovalRequired(), summary))
                .ifPresent(snapshot -> sync.applyTo(leave, snapshot));
    }

    // ---------- read ----------

    public List<LeaveResponse> myLeaves(Jwt caller) {
        List<LeaveRequest> leaves = repository.findByEmployeeKeycloakIdOrderByStartDateDesc(caller.getSubject());
        fillMissingEmployeeInfo(leaves);
        return leaves.stream().map(LeaveResponse::from).toList();
    }

    // Requests made while employee-service or approval-service was down have no employee id or no approval,
    // so no manager sees them. Finish them now that the services answer again.
    private void fillMissingEmployeeInfo(List<LeaveRequest> leaves) {
        List<LeaveRequest> incomplete = leaves.stream()
                .filter(l -> l.isPending() && l.getApprovalId() == null)
                .toList();
        if (incomplete.isEmpty()) {
            return;
        }
        EmployeeDto me = employees.me();
        if (!me.isKnown()) {
            return;                                     // still down: try again next time
        }
        incomplete.forEach(l -> {
            l.setEmployeeId(me.id());
            l.setEmployeeName(me.fullName());
            l.setEmployeeEmail(me.email());
            startApproval(l, types.get(l.getLeaveTypeCode()));
        });                                             // saved at commit (managed entities)
    }

    @Transactional(readOnly = true)
    public List<LeaveResponse> pendingForMyTeam() {
        EmployeeDto me = requireKnown(employees.me());
        return repository.findByCurrentApproverIdAndStatusOrderByStartDate(me.id(), LeaveStatus.PENDING).stream()
                .map(LeaveResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<LeaveResponse> awaitingHr() {
        return repository.findByAwaitingHrTrueAndStatusOrderByStartDate(LeaveStatus.PENDING).stream()
                .map(LeaveResponse::from)
                .toList();
    }

    // HR overview of all requests touching [from, to], optionally one status
    @Transactional(readOnly = true)
    public List<LeaveResponse> search(LeaveStatus status, LocalDate from, LocalDate to) {
        return repository.findByStartDateLessThanEqualAndEndDateGreaterThanEqualOrderByStartDateDesc(to, from).stream()
                .filter(l -> status == null || l.getStatus() == status)
                .map(LeaveResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public LeaveResponse get(Long id, Jwt caller, boolean isHr) {
        LeaveRequest leave = getOrThrow(id);
        requireCanView(leave, caller, isHr);
        return LeaveResponse.from(leave);
    }

    @Transactional(readOnly = true)
    public List<LeaveHistoryResponse> history(Long id, Jwt caller, boolean isHr) {
        LeaveRequest leave = getOrThrow(id);
        requireCanView(leave, caller, isHr);
        return history.findByLeaveIdOrderByAtAscIdAsc(id).stream().map(LeaveHistoryResponse::from).toList();
    }

    // The owner, anyone in the approval line, or HR
    private void requireCanView(LeaveRequest leave, Jwt caller, boolean isHr) {
        if (isHr || leave.getEmployeeKeycloakId().equals(caller.getSubject())) {
            return;
        }
        EmployeeDto me = employees.me();
        if (me.isKnown() && leave.getApproverIds().contains(me.id())) {
            return;
        }
        throw new ForbiddenException("You can only see your own leave requests or ones you approve");
    }

    // ---------- decide (approval-service decides; we copy the result) ----------

    // Not in a transaction: no database lock is held while approval-service works (it calls back
    // /approval-check). ApprovalSync then copies the answer in a short transaction of its own.
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public LeaveResponse approve(Long id, Jwt caller, boolean isHr, String note) {
        return decide(id, caller, LeaveStatus.APPROVED, note);
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public LeaveResponse reject(Long id, Jwt caller, boolean isHr, String note) {
        return decide(id, caller, LeaveStatus.REJECTED, note);
    }

    private LeaveResponse decide(Long id, Jwt caller, LeaveStatus decision, String note) {
        LeaveRequest leave = getOrThrow(id);
        requirePending(leave);
        if (leave.getEmployeeKeycloakId().equals(caller.getSubject())) {
            throw new ForbiddenException("You can't approve or reject your own leave request");
        }
        if (leave.getApprovalId() == null) {
            throw new ServiceUnavailableException(
                    "The approvers of this request are not known yet: it is started when its owner opens their leaves");
        }
        ApprovalSnapshot result = decision == LeaveStatus.APPROVED
                ? approvals.approve(leave.getApprovalId(), note)
                : approvals.reject(leave.getApprovalId(), note);
        return sync.apply(id, result)
                .orElseThrow(() -> new NotFoundException("Leave request " + id + " not found"));
    }

    // Called by approval-service (with the approver's token) before the final approval:
    // 204 = still fine, 409 = no longer pending or not enough balance left.
    @Transactional(readOnly = true)
    public void approvalCheck(Long id) {
        LeaveRequest leave = getOrThrow(id);
        requirePending(leave);
        requireBalanceStillFits(leave);
    }

    // HR may have lowered the entitlement since the request was made
    private void requireBalanceStillFits(LeaveRequest leave) {
        if (leave.getEmployeeId() == null || leave.getDays() == null) {
            return;
        }
        LeaveType type = types.get(leave.getLeaveTypeCode());
        EmployeeDto owner = employees.employee(leave.getEmployeeId());
        if (!owner.isKnown()) {
            owner = new EmployeeDto(leave.getEmployeeId(), leave.getEmployeeName(), leave.getEmployeeEmail(), null);
        }
        Double available = balances.availableIgnoringPending(owner, type, leave.getStartDate().getYear());
        if (available != null && leave.getDays() > available) {
            throw new ConflictException("Not enough " + type.getName() + " left: " + available
                    + " day(s) available, this request needs " + leave.getDays());
        }
    }

    public LeaveResponse cancel(Long id, Jwt caller) {
        LeaveRequest leave = getOrThrow(id);
        if (!leave.getEmployeeKeycloakId().equals(caller.getSubject())) {
            throw new ForbiddenException("You can only cancel your own leave requests");
        }
        requirePending(leave);
        LeaveStatus before = leave.getStatus();
        leave.cancel();
        record(leave, before, "CANCELLED", caller, null);
        if (leave.getApprovalId() != null) {
            approvals.cancel(leave.getApprovalId());      // best effort, see ApprovalGateway.cancel
        }
        return LeaveResponse.from(leave);
    }

    // ---------- helpers ----------

    private void record(LeaveRequest leave, LeaveStatus before, String action, Jwt caller, String note) {
        history.save(new LeaveHistory(leave.getId(), before, leave.getStatus(), action,
                caller.getClaimAsString("preferred_username"), note));
    }

    private static EmployeeDto requireKnown(EmployeeDto employee) {
        if (!employee.isKnown()) {
            throw new ServiceUnavailableException("employee-service is unavailable, try again later");
        }
        return employee;
    }

    private static void requirePending(LeaveRequest leave) {
        if (!leave.isPending()) {
            throw new ConflictException("Leave request " + leave.getId() + " is already " + leave.getStatus());
        }
    }

    private LeaveRequest getOrThrow(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Leave request " + id + " not found"));
    }
}
