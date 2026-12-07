package com.lsb.portal.leave.service;

import com.lsb.portal.leave.dto.CreateLeaveRequest;
import com.lsb.portal.leave.dto.EmployeeDto;
import com.lsb.portal.leave.dto.LeaveResponse;
import com.lsb.portal.leave.entity.LeaveRequest;
import com.lsb.portal.leave.entity.LeaveStatus;
import com.lsb.portal.leave.exception.BadRequestException;
import com.lsb.portal.leave.exception.ConflictException;
import com.lsb.portal.leave.exception.ForbiddenException;
import com.lsb.portal.leave.exception.NotFoundException;
import com.lsb.portal.leave.exception.ServiceUnavailableException;
import com.lsb.portal.leave.messaging.LeaveDecidedEvent;
import com.lsb.portal.leave.messaging.LeaveEventPublisher;
import com.lsb.portal.leave.messaging.LeaveRequestedEvent;
import com.lsb.portal.leave.repository.LeaveRequestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

// Business rules for leave requests (docs/Mini-Project-Company-Portal.md §5):
//  - endDate ≥ startDate, and a request can't start in the past          → 400
//  - no overlap with the employee's other PENDING / APPROVED requests    → 409
//  - only the employee's manager can approve or reject                   → 403
//  - only the owner can cancel, and only while PENDING                   → 403 / 409
@Service
@Transactional
@RequiredArgsConstructor
public class LeaveService {

    private final LeaveRequestRepository repository;
    private final EmployeeLookup employees;
    private final LeaveEventPublisher events;
    private final Clock clock;

    public LeaveResponse request(Jwt caller, CreateLeaveRequest dto) {
        if (dto.endDate().isBefore(dto.startDate())) {
            throw new BadRequestException("endDate must be on or after startDate");
        }
        if (dto.startDate().isBefore(LocalDate.now(clock))) {
            throw new BadRequestException("A leave request can't start in the past");
        }
        if (repository.existsOverlap(caller.getSubject(), dto.startDate(), dto.endDate())) {
            throw new ConflictException("You already have a leave request in these dates");
        }

        // Sync call (Feign) through the circuit breaker; unknown() if employee-service is down
        EmployeeDto me = employees.me();
        EmployeeDto manager = me.isKnown() && me.managerId() != null
                ? employees.managerOf(me.id())
                : EmployeeDto.unknown();

        LeaveRequest leave = new LeaveRequest(caller.getSubject(), dto.type(), dto.startDate(), dto.endDate(), dto.reason());
        leave.setEmployeeId(me.id());
        leave.setEmployeeName(me.isKnown() ? me.fullName() : caller.getClaimAsString("name"));
        leave.setEmployeeEmail(me.isKnown() ? me.email() : caller.getClaimAsString("email"));
        leave.setManagerId(manager.id());
        LeaveRequest saved = repository.save(leave);

        // Async (RabbitMQ): notification-service tells the manager
        events.leaveRequested(new LeaveRequestedEvent(saved.getId(), saved.getEmployeeId(), saved.getEmployeeName(),
                manager.id(), manager.email(), saved.getStartDate(), saved.getEndDate(), saved.getType().name()));
        return LeaveResponse.from(saved);
    }

    public List<LeaveResponse> myLeaves(Jwt caller) {
        List<LeaveRequest> leaves = repository.findByEmployeeKeycloakIdOrderByStartDateDesc(caller.getSubject());
        fillMissingEmployeeInfo(leaves);
        return leaves.stream().map(LeaveResponse::from).toList();
    }

    // Requests made while employee-service was down have no employeeId / managerId (fallback),
    // so the manager can't see them in /team. Fill them in now that employee-service answers again.
    private void fillMissingEmployeeInfo(List<LeaveRequest> leaves) {
        List<LeaveRequest> incomplete = leaves.stream()
                .filter(l -> l.isPending() && (l.getEmployeeId() == null || l.getManagerId() == null))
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
            l.setManagerId(me.managerId());
            l.setEmployeeName(me.fullName());
            l.setEmployeeEmail(me.email());
        });                                             // saved at commit (managed entities)
    }

    @Transactional(readOnly = true)
    public List<LeaveResponse> pendingForMyTeam() {
        EmployeeDto me = requireKnown(employees.me());
        return repository.findByManagerIdAndStatusOrderByStartDate(me.id(), LeaveStatus.PENDING).stream()
                .map(LeaveResponse::from)
                .toList();
    }

    public LeaveResponse approve(Long id) {
        return decide(id, LeaveStatus.APPROVED);
    }

    public LeaveResponse reject(Long id) {
        return decide(id, LeaveStatus.REJECTED);
    }

    public LeaveResponse cancel(Long id, Jwt caller) {
        LeaveRequest leave = getOrThrow(id);
        if (!leave.getEmployeeKeycloakId().equals(caller.getSubject())) {
            throw new ForbiddenException("You can only cancel your own leave requests");
        }
        requirePending(leave);
        leave.setStatus(LeaveStatus.CANCELLED);
        return LeaveResponse.from(leave);
    }

    private LeaveResponse decide(Long id, LeaveStatus decision) {
        LeaveRequest leave = getOrThrow(id);
        requirePending(leave);
        EmployeeDto me = requireKnown(employees.me());

        // The manager was not known when the request was made (fallback): try to find it now
        if (leave.getManagerId() == null && leave.getEmployeeId() != null) {
            leave.setManagerId(employees.managerOf(leave.getEmployeeId()).id());
        }
        if (leave.getManagerId() == null) {
            throw new ServiceUnavailableException("The manager of this request is not known yet, try again later");
        }
        if (!leave.getManagerId().equals(me.id())) {
            throw new ForbiddenException("Only the employee's manager can approve or reject this request");
        }

        leave.decide(decision, me.id());
        events.leaveDecided(new LeaveDecidedEvent(leave.getId(), leave.getEmployeeId(), leave.getEmployeeEmail(),
                decision.name(), me.id(), leave.getDecidedAt()));
        return LeaveResponse.from(leave);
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
