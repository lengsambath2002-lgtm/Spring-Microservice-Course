package com.lsb.portal.leave.service;

import com.lsb.portal.leave.dto.CreateLeaveRequest;
import com.lsb.portal.leave.dto.EmployeeDto;
import com.lsb.portal.leave.dto.LeaveResponse;
import com.lsb.portal.leave.entity.LeaveRequest;
import com.lsb.portal.leave.entity.LeaveStatus;
import com.lsb.portal.leave.entity.LeaveType;
import com.lsb.portal.leave.exception.BadRequestException;
import com.lsb.portal.leave.exception.ConflictException;
import com.lsb.portal.leave.exception.ForbiddenException;
import com.lsb.portal.leave.exception.ServiceUnavailableException;
import com.lsb.portal.leave.messaging.LeaveDecidedEvent;
import com.lsb.portal.leave.messaging.LeaveEventPublisher;
import com.lsb.portal.leave.messaging.LeaveRequestedEvent;
import com.lsb.portal.leave.repository.LeaveRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

// Topic 5: the business rules, with every collaborator mocked. "Today" is fixed to 1 Jan 2027.
@ExtendWith(MockitoExtension.class)
class LeaveServiceTest {

    static final LocalDate TODAY = LocalDate.of(2027, 1, 1);
    static final EmployeeDto ALICE = new EmployeeDto(2L, "Alice Smith", "alice@lsb.com", 1L);
    static final EmployeeDto BOB = new EmployeeDto(1L, "Bob Jones", "bob@lsb.com", null);

    @Mock LeaveRequestRepository repository;
    @Mock EmployeeLookup employees;
    @Mock LeaveEventPublisher events;

    LeaveService service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(TODAY.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        service = new LeaveService(repository, employees, events, clock);
    }

    static Jwt token(String sub, String name) {
        return Jwt.withTokenValue("t").header("alg", "none").subject(sub).claim("name", name).build();
    }

    static CreateLeaveRequest leave(LocalDate start, LocalDate end) {
        return new CreateLeaveRequest(LeaveType.VACATION, start, end, "Family trip");
    }

    static LeaveRequest pendingLeaveOfAlice(Long managerId) {
        LeaveRequest l = new LeaveRequest("kc-alice", LeaveType.VACATION, TODAY.plusDays(9), TODAY.plusDays(13), null);
        l.setEmployeeId(ALICE.id());
        l.setManagerId(managerId);
        return l;
    }

    // ---------- request ----------

    @Test
    void endBeforeStart_is400() {
        assertThatThrownBy(() -> service.request(token("kc-alice", "Alice"), leave(TODAY.plusDays(5), TODAY.plusDays(4))))
                .isInstanceOf(BadRequestException.class);
        verifyNoInteractions(repository, events);
    }

    @Test
    void startInThePast_is400() {
        assertThatThrownBy(() -> service.request(token("kc-alice", "Alice"), leave(TODAY.minusDays(1), TODAY)))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void overlap_is409() {
        when(repository.existsOverlap("kc-alice", TODAY.plusDays(9), TODAY.plusDays(13))).thenReturn(true);

        assertThatThrownBy(() -> service.request(token("kc-alice", "Alice"), leave(TODAY.plusDays(9), TODAY.plusDays(13))))
                .isInstanceOf(ConflictException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void request_savesPending_andTellsTheManager() {
        when(employees.me()).thenReturn(ALICE);
        when(employees.managerOf(2L)).thenReturn(BOB);
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        LeaveResponse response = service.request(token("kc-alice", "Alice"), leave(TODAY.plusDays(9), TODAY.plusDays(13)));

        assertThat(response.status()).isEqualTo(LeaveStatus.PENDING);
        assertThat(response.managerId()).isEqualTo(1L);
        ArgumentCaptor<LeaveRequestedEvent> event = ArgumentCaptor.forClass(LeaveRequestedEvent.class);
        verify(events).leaveRequested(event.capture());
        assertThat(event.getValue().managerEmail()).isEqualTo("bob@lsb.com");
        assertThat(event.getValue().employeeName()).isEqualTo("Alice Smith");
    }

    @Test
    void request_whenEmployeeServiceIsDown_isStillSaved() {
        when(employees.me()).thenReturn(EmployeeDto.unknown());          // circuit breaker fallback
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        LeaveResponse response = service.request(token("kc-alice", "Alice (from token)"), leave(TODAY.plusDays(9), TODAY.plusDays(13)));

        assertThat(response.status()).isEqualTo(LeaveStatus.PENDING);
        assertThat(response.managerId()).isNull();
        assertThat(response.employeeName()).isEqualTo("Alice (from token)");
        verify(employees, never()).managerOf(any());
    }

    @Test
    void myLeaves_fillsInRequestsMadeWhileEmployeeServiceWasDown() {
        LeaveRequest madeDuringOutage = new LeaveRequest("kc-alice", LeaveType.SICK, TODAY.plusDays(3), TODAY.plusDays(3), null);
        when(repository.findByEmployeeKeycloakIdOrderByStartDateDesc("kc-alice")).thenReturn(java.util.List.of(madeDuringOutage));
        when(employees.me()).thenReturn(ALICE);

        LeaveResponse response = service.myLeaves(token("kc-alice", "Alice")).getFirst();

        assertThat(response.employeeId()).isEqualTo(2L);
        assertThat(response.managerId()).isEqualTo(1L);          // now visible in Bob's /team list
    }

    // ---------- approve / reject ----------

    @Test
    void approve_byTheManager() {
        when(repository.findById(5L)).thenReturn(Optional.of(pendingLeaveOfAlice(1L)));
        when(employees.me()).thenReturn(BOB);

        LeaveResponse response = service.approve(5L);

        assertThat(response.status()).isEqualTo(LeaveStatus.APPROVED);
        assertThat(response.approverId()).isEqualTo(1L);
        verify(events).leaveDecided(any(LeaveDecidedEvent.class));
    }

    @Test
    void approve_bySomeoneElse_is403() {
        when(repository.findById(5L)).thenReturn(Optional.of(pendingLeaveOfAlice(1L)));
        when(employees.me()).thenReturn(new EmployeeDto(9L, "Other Manager", "x@lsb.com", null));

        assertThatThrownBy(() -> service.approve(5L)).isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(events);
    }

    @Test
    void reject_alreadyDecided_is409() {
        LeaveRequest decided = pendingLeaveOfAlice(1L);
        decided.decide(LeaveStatus.APPROVED, 1L);
        when(repository.findById(5L)).thenReturn(Optional.of(decided));

        assertThatThrownBy(() -> service.reject(5L)).isInstanceOf(ConflictException.class);
    }

    @Test
    void approve_resolvesAMissingManager() {
        when(repository.findById(5L)).thenReturn(Optional.of(pendingLeaveOfAlice(null)));
        when(employees.me()).thenReturn(BOB);
        when(employees.managerOf(2L)).thenReturn(BOB);

        assertThat(service.approve(5L).status()).isEqualTo(LeaveStatus.APPROVED);
    }

    @Test
    void approve_whenEmployeeServiceIsDown_is503() {
        when(repository.findById(5L)).thenReturn(Optional.of(pendingLeaveOfAlice(1L)));
        when(employees.me()).thenReturn(EmployeeDto.unknown());

        assertThatThrownBy(() -> service.approve(5L)).isInstanceOf(ServiceUnavailableException.class);
    }

    // ---------- cancel ----------

    @Test
    void cancel_ownPendingRequest() {
        when(repository.findById(5L)).thenReturn(Optional.of(pendingLeaveOfAlice(1L)));

        assertThat(service.cancel(5L, token("kc-alice", "Alice")).status()).isEqualTo(LeaveStatus.CANCELLED);
    }

    @Test
    void cancel_someoneElsesRequest_is403() {
        when(repository.findById(5L)).thenReturn(Optional.of(pendingLeaveOfAlice(1L)));

        assertThatThrownBy(() -> service.cancel(5L, token("kc-bob", "Bob"))).isInstanceOf(ForbiddenException.class);
    }
}
