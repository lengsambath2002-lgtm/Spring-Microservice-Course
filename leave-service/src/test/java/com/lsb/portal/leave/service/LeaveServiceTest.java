package com.lsb.portal.leave.service;

import com.lsb.portal.leave.ApprovalSnapshots;
import com.lsb.portal.leave.dto.ApprovalSnapshot;
import com.lsb.portal.leave.dto.CreateApprovalRequest;
import com.lsb.portal.leave.dto.CreateLeaveRequest;
import com.lsb.portal.leave.dto.EmployeeDto;
import com.lsb.portal.leave.dto.LeaveResponse;
import com.lsb.portal.leave.entity.LeaveRequest;
import com.lsb.portal.leave.entity.LeaveStatus;
import com.lsb.portal.leave.entity.LeaveType;
import com.lsb.portal.leave.entity.Shift;
import com.lsb.portal.leave.exception.BadRequestException;
import com.lsb.portal.leave.exception.ConflictException;
import com.lsb.portal.leave.exception.ForbiddenException;
import com.lsb.portal.leave.exception.ServiceUnavailableException;
import com.lsb.portal.leave.messaging.LeaveDecidedEvent;
import com.lsb.portal.leave.messaging.LeaveEventPublisher;
import com.lsb.portal.leave.messaging.LeaveRequestedEvent;
import com.lsb.portal.leave.repository.LeaveHistoryRepository;
import com.lsb.portal.leave.repository.LeaveRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.PlatformTransactionManager;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Topic 5: the business rules, with every collaborator mocked. "Today" is Friday 1 Jan 2027.
// Alice's approval line (in approval-service): Bob (1, level 1) → Carol (3, level 2). Hana (4) is HR.
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class LeaveServiceTest {

    static final LocalDate TODAY = LocalDate.of(2027, 1, 1);
    static final LocalDate MON = LocalDate.of(2027, 1, 11);
    static final LocalDate FRI = LocalDate.of(2027, 1, 15);
    static final LocalDate SAT = LocalDate.of(2027, 1, 9);

    static final EmployeeDto ALICE = new EmployeeDto(2L, "Alice Smith", "alice@lsb.com", 1L);
    static final EmployeeDto BOB = new EmployeeDto(1L, "Bob Jones", "bob@lsb.com", 3L);
    static final EmployeeDto CAROL = new EmployeeDto(3L, "Carol Lee", "carol@lsb.com", null);
    static final EmployeeDto HANA = new EmployeeDto(4L, "Hana Kim", "hana@lsb.com", null);

    @Mock LeaveRequestRepository repository;
    @Mock LeaveHistoryRepository history;
    @Mock EmployeeLookup employees;
    @Mock LeaveEventPublisher events;
    @Mock LeaveTypeService types;
    @Mock LeaveBalanceService balances;
    @Mock LeavePolicyService policies;
    @Mock WorkCalendar calendar;
    @Mock ApprovalGateway approvals;
    @Mock PlatformTransactionManager transactions;

    LeaveService service;
    ApprovalSync sync;
    LeaveType annual;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(TODAY.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        sync = new ApprovalSync(repository, history, events, transactions);   // real copy logic, mocked storage
        service = new LeaveService(repository, history, employees, approvals, sync, types, balances, policies,
                calendar, clock);

        annual = type("ANNUAL_LEAVE", 2, false, null, null);
        when(types.requireRequestable("ANNUAL_LEAVE")).thenReturn(annual);
        when(types.get("ANNUAL_LEAVE")).thenReturn(annual);
        when(policies.get()).thenReturn(LeavePolicyService.defaults());
        when(calendar.between(any(), any()))
                .thenReturn(new WorkCalendar.Days(EnumSet.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY), Set.of()));
        when(balances.remaining(any(), any(), anyInt())).thenReturn(18.0);
        when(balances.availableIgnoringPending(any(), any(), anyInt())).thenReturn(18.0);
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(employees.employee(1L)).thenReturn(BOB);
        when(employees.employee(2L)).thenReturn(ALICE);
        when(employees.employee(3L)).thenReturn(CAROL);
    }

    static LeaveType type(String code, int levels, boolean hr, Double min, Double max) {
        LeaveType t = new LeaveType(code, code);
        t.setDefaultDays(18);
        t.setApprovalLevels(levels);
        t.setRequiresHrApproval(hr);
        t.setMinDaysPerRequest(min);
        t.setMaxDaysPerRequest(max);
        return t;
    }

    static Jwt token(String sub, String username) {
        return Jwt.withTokenValue("t").header("alg", "none").subject(sub)
                .claim("name", username).claim("preferred_username", username).build();
    }

    static final Jwt ALICE_TOKEN = token("kc-alice", "alice");
    static final Jwt BOB_TOKEN = token("kc-bob", "bob");
    static final Jwt CAROL_TOKEN = token("kc-carol", "carol");
    static final Jwt HANA_TOKEN = token("kc-hana", "hana");

    static CreateLeaveRequest leave(LocalDate start, LocalDate end) {
        return new CreateLeaveRequest("ANNUAL_LEAVE", start, end, "Family trip");
    }

    // Alice's 5-day leave, waiting at level 1 (Bob), then level 2 (Carol)
    static LeaveRequest pendingLeaveOfAlice(boolean hrRequired) {
        LeaveRequest l = new LeaveRequest("kc-alice", "ANNUAL_LEAVE", MON, Shift.MORNING, FRI, Shift.AFTERNOON, null);
        l.setEmployeeId(ALICE.id());
        l.setDays(5.0);
        l.applyApproval(ApprovalSnapshots.pending(5L, List.of(1L, 3L), 1, hrRequired, "bob@lsb.com"));
        return l;
    }

    // ---------- request: validation ----------

    @Test
    void endBeforeStart_is400() {
        assertThatThrownBy(() -> service.request(ALICE_TOKEN, leave(FRI, MON)))
                .isInstanceOf(BadRequestException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void sameDay_afternoonToMorning_is400() {
        CreateLeaveRequest dto = new CreateLeaveRequest("ANNUAL_LEAVE", MON, Shift.AFTERNOON, MON, Shift.MORNING, null);
        assertThatThrownBy(() -> service.request(ALICE_TOKEN, dto)).isInstanceOf(BadRequestException.class);
    }

    @Test
    void startInThePast_is400() {
        assertThatThrownBy(() -> service.request(ALICE_TOKEN, leave(TODAY.minusDays(4), MON)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("past");
    }

    @Test
    void startOnAWeekend_is400() {
        assertThatThrownBy(() -> service.request(ALICE_TOKEN, leave(SAT, MON)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("weekend");
    }

    @Test
    void belowTheTypesMinimum_is400() {
        when(types.requireRequestable("SICK_LEAVE")).thenReturn(type("SICK_LEAVE", 1, true, 3.0, null));
        CreateLeaveRequest oneDay = new CreateLeaveRequest("SICK_LEAVE", MON, MON, "flu");

        assertThatThrownBy(() -> service.request(ALICE_TOKEN, oneDay))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("at least 3.0");
    }

    @Test
    void aboveTheTypesMaximum_is400() {
        when(types.requireRequestable("SPECIAL_LEAVE")).thenReturn(type("SPECIAL_LEAVE", 1, true, null, 2.0));
        CreateLeaveRequest week = new CreateLeaveRequest("SPECIAL_LEAVE", MON, FRI, "wedding");

        assertThatThrownBy(() -> service.request(ALICE_TOKEN, week))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("more than 2.0");
    }

    @Test
    void notEnoughBalance_is400() {
        when(employees.me()).thenReturn(ALICE);
        when(balances.remaining(ALICE, annual, 2027)).thenReturn(3.0);

        assertThatThrownBy(() -> service.request(ALICE_TOKEN, leave(MON, FRI)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("3.0 day(s) remaining, 5.0 requested");
    }

    @Test
    void overlap_is409() {
        when(repository.findActiveTouching("kc-alice", MON, FRI)).thenReturn(List.of(pendingLeaveOfAlice(false)));

        assertThatThrownBy(() -> service.request(ALICE_TOKEN, leave(MON, FRI)))
                .isInstanceOf(ConflictException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void halfDays_thatDontTouch_areNotAnOverlap() {
        LeaveRequest morningOnly = new LeaveRequest("kc-alice", "ANNUAL_LEAVE", MON, Shift.MORNING, MON, Shift.MORNING, null);
        when(repository.findActiveTouching("kc-alice", MON, MON)).thenReturn(List.of(morningOnly));
        when(employees.me()).thenReturn(ALICE);

        LeaveResponse response = service.request(ALICE_TOKEN,
                new CreateLeaveRequest("ANNUAL_LEAVE", MON, Shift.AFTERNOON, MON, Shift.AFTERNOON, null));

        assertThat(response.days()).isEqualTo(0.5);
    }

    // ---------- request: the approval is started in approval-service ----------

    @Test
    void request_startsTheApproval_withTheTypesLevels_andTellsLevel1() {
        when(employees.me()).thenReturn(ALICE);
        when(approvals.create(any())).thenReturn(Optional.of(
                ApprovalSnapshots.pending(null, List.of(1L, 3L), 1, false, "bob@lsb.com")));

        LeaveResponse response = service.request(ALICE_TOKEN, leave(MON, FRI));

        ArgumentCaptor<CreateApprovalRequest> sent = ArgumentCaptor.forClass(CreateApprovalRequest.class);
        verify(approvals).create(sent.capture());
        assertThat(sent.getValue().requestType()).isEqualTo("LEAVE");
        assertThat(sent.getValue().levels()).isEqualTo(2);                // the leave type's approvalLevels
        assertThat(sent.getValue().hrRequired()).isFalse();
        assertThat(sent.getValue().employeeId()).isEqualTo(2L);

        assertThat(response.status()).isEqualTo(LeaveStatus.PENDING);
        assertThat(response.days()).isEqualTo(5.0);
        assertThat(response.approverIds()).containsExactly(1L, 3L);
        assertThat(response.stage()).isEqualTo("WAITING_MANAGER_LEVEL_1");
        assertThat(response.managerId()).isEqualTo(1L);
        ArgumentCaptor<LeaveRequestedEvent> event = ArgumentCaptor.forClass(LeaveRequestedEvent.class);
        verify(events).leaveRequested(event.capture());
        assertThat(event.getValue().managerEmail()).isEqualTo("bob@lsb.com");
        assertThat(event.getValue().employeeName()).isEqualTo("Alice Smith");
        verify(history).save(any());                                       // REQUESTED only
    }

    @Test
    void request_typeThatNeedsHr_asksForIt() {
        when(types.requireRequestable("SICK_LEAVE")).thenReturn(type("SICK_LEAVE", 1, true, null, null));
        when(employees.me()).thenReturn(ALICE);
        when(approvals.create(any())).thenReturn(Optional.of(
                ApprovalSnapshots.pending(null, List.of(1L), 1, true, "bob@lsb.com")));

        service.request(ALICE_TOKEN, new CreateLeaveRequest("SICK_LEAVE", MON, FRI, "flu"));

        verify(approvals).create(argThat(r -> r.levels() == 1 && r.hrRequired()));
    }

    @Test
    void request_withNobodyInTheLine_goesToHr() {
        when(employees.me()).thenReturn(ALICE);
        when(approvals.create(any())).thenReturn(Optional.of(
                ApprovalSnapshots.pending(null, List.of(), 1, false, null)));

        LeaveResponse response = service.request(ALICE_TOKEN, leave(MON, FRI));

        assertThat(response.approverIds()).isEmpty();
        assertThat(response.stage()).isEqualTo("WAITING_HR");
        verify(events, never()).leaveRequested(any());
    }

    @Test
    void request_whenEmployeeServiceIsDown_isStillSaved() {
        when(employees.me()).thenReturn(EmployeeDto.unknown());          // circuit breaker fallback

        LeaveResponse response = service.request(token("kc-alice", "Alice (from token)"), leave(MON, FRI));

        assertThat(response.status()).isEqualTo(LeaveStatus.PENDING);
        assertThat(response.managerId()).isNull();
        assertThat(response.stage()).isEqualTo("WAITING_APPROVER_LOOKUP");
        assertThat(response.employeeName()).isEqualTo("Alice (from token)");
        verify(approvals, never()).create(any());
    }

    @Test
    void request_whenApprovalServiceIsDown_isSavedAndStartedLater() {
        when(employees.me()).thenReturn(ALICE);
        when(approvals.create(any())).thenReturn(Optional.empty());

        LeaveResponse response = service.request(ALICE_TOKEN, leave(MON, FRI));

        assertThat(response.stage()).isEqualTo("WAITING_APPROVER_LOOKUP");
        assertThat(response.employeeId()).isEqualTo(2L);
        verify(events, never()).leaveRequested(any());
    }

    @Test
    void myLeaves_startsTheApprovalOfRequestsMadeDuringAnOutage() {
        LeaveRequest madeDuringOutage = new LeaveRequest("kc-alice", "ANNUAL_LEAVE", MON, Shift.MORNING, MON,
                Shift.AFTERNOON, null);
        when(repository.findByEmployeeKeycloakIdOrderByStartDateDesc("kc-alice")).thenReturn(List.of(madeDuringOutage));
        when(employees.me()).thenReturn(ALICE);
        when(approvals.create(any())).thenReturn(Optional.of(
                ApprovalSnapshots.pending(null, List.of(1L, 3L), 1, false, "bob@lsb.com")));

        LeaveResponse response = service.myLeaves(ALICE_TOKEN).getFirst();

        assertThat(response.employeeId()).isEqualTo(2L);
        assertThat(response.approverIds()).containsExactly(1L, 3L);
        assertThat(response.currentApproverId()).isEqualTo(1L);          // now in Bob's /team list
    }

    // ---------- approve / reject: passed on to approval-service, its answer copied here ----------

    @Test
    void level1Approves_thenItIsLevel2sTurn() {
        LeaveRequest leave = pendingLeaveOfAlice(false);
        when(repository.findById(5L)).thenReturn(Optional.of(leave));
        when(approvals.approve(ApprovalSnapshots.APPROVAL_ID, "ok")).thenReturn(ApprovalSnapshots.pending(5L,
                List.of(1L, 3L), 2, false, "carol@lsb.com", ApprovalSnapshots.decision(1, 1L, "bob", "APPROVED")));

        LeaveResponse response = service.approve(5L, BOB_TOKEN, false, "ok");

        assertThat(response.status()).isEqualTo(LeaveStatus.PENDING);
        assertThat(response.stage()).isEqualTo("WAITING_MANAGER_LEVEL_2");
        assertThat(response.currentApproverId()).isEqualTo(3L);
        assertThat(response.approvals()).hasSize(1);
        ArgumentCaptor<LeaveRequestedEvent> next = ArgumentCaptor.forClass(LeaveRequestedEvent.class);
        verify(events).leaveRequested(next.capture());
        assertThat(next.getValue().managerEmail()).isEqualTo("carol@lsb.com");
        verify(events, never()).leaveDecided(any());
        verify(history).save(argThat(h -> "APPROVED_LEVEL_1".equals(h.getAction())));
    }

    @Test
    void lastLevelApproves_thenItIsApproved() {
        when(repository.findById(5L)).thenReturn(Optional.of(pendingLeaveOfAlice(false)));
        when(approvals.approve(eq(ApprovalSnapshots.APPROVAL_ID), any())).thenReturn(ApprovalSnapshots.decided(5L,
                List.of(1L, 3L), "APPROVED", ApprovalSnapshots.decision(1, 1L, "bob", "APPROVED"),
                ApprovalSnapshots.decision(2, 3L, "carol", "APPROVED")));

        LeaveResponse response = service.approve(5L, CAROL_TOKEN, false, null);

        assertThat(response.status()).isEqualTo(LeaveStatus.APPROVED);
        assertThat(response.approverId()).isEqualTo(3L);
        verify(events).leaveDecided(any(LeaveDecidedEvent.class));
    }

    @Test
    void hrDecision_isLevel0() {
        when(repository.findById(5L)).thenReturn(Optional.of(pendingLeaveOfAlice(false)));
        when(approvals.approve(eq(ApprovalSnapshots.APPROVAL_ID), any())).thenReturn(ApprovalSnapshots.decided(5L,
                List.of(1L, 3L), "APPROVED", ApprovalSnapshots.decision(0, 4L, "hana", "APPROVED")));

        LeaveResponse response = service.approve(5L, HANA_TOKEN, true, null);

        assertThat(response.status()).isEqualTo(LeaveStatus.APPROVED);
        assertThat(response.approvals().getFirst().level()).isZero();
        verify(history).save(argThat(h -> "APPROVED_BY_HR".equals(h.getAction())));
    }

    @Test
    void oneRejection_endsIt() {
        when(repository.findById(5L)).thenReturn(Optional.of(pendingLeaveOfAlice(false)));
        when(approvals.reject(eq(ApprovalSnapshots.APPROVAL_ID), any())).thenReturn(ApprovalSnapshots.decided(5L,
                List.of(1L, 3L), "REJECTED", ApprovalSnapshots.decision(1, 1L, "bob", "REJECTED")));

        LeaveResponse response = service.reject(5L, BOB_TOKEN, false, "busy week");

        assertThat(response.status()).isEqualTo(LeaveStatus.REJECTED);
        verify(events).leaveDecided(any(LeaveDecidedEvent.class));
    }

    @Test
    void approvalServicesRefusal_isPassedOn() {
        when(repository.findById(5L)).thenReturn(Optional.of(pendingLeaveOfAlice(false)));
        when(approvals.approve(any(), any())).thenThrow(new ForbiddenException("Not your turn yet"));

        assertThatThrownBy(() -> service.approve(5L, CAROL_TOKEN, false, null))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("Not your turn");
        verify(events, never()).leaveDecided(any());
    }

    @Test
    void nobodyDecidesTheirOwnLeave() {
        when(repository.findById(5L)).thenReturn(Optional.of(pendingLeaveOfAlice(false)));

        assertThatThrownBy(() -> service.approve(5L, ALICE_TOKEN, true, null))
                .isInstanceOf(ForbiddenException.class);
        verify(approvals, never()).approve(any(), any());
    }

    @Test
    void alreadyDecided_is409() {
        LeaveRequest decided = pendingLeaveOfAlice(false);
        decided.applyApproval(ApprovalSnapshots.decided(5L, List.of(1L, 3L), "REJECTED",
                ApprovalSnapshots.decision(1, 1L, "bob", "REJECTED")));
        when(repository.findById(5L)).thenReturn(Optional.of(decided));

        assertThatThrownBy(() -> service.reject(5L, BOB_TOKEN, false, null)).isInstanceOf(ConflictException.class);
    }

    @Test
    void approve_beforeTheApprovalIsStarted_is503() {
        LeaveRequest noApproval = new LeaveRequest("kc-alice", "ANNUAL_LEAVE", MON, Shift.MORNING, FRI, Shift.AFTERNOON, null);
        when(repository.findById(5L)).thenReturn(Optional.of(noApproval));

        assertThatThrownBy(() -> service.approve(5L, BOB_TOKEN, false, null))
                .isInstanceOf(ServiceUnavailableException.class);
    }

    @Test
    void theSameChange_copiedTwice_notifiesOnce() {
        LeaveRequest leave = pendingLeaveOfAlice(false);
        when(repository.findById(5L)).thenReturn(Optional.of(leave));
        ApprovalSnapshot level2 = ApprovalSnapshots.pending(5L, List.of(1L, 3L), 2, false, "carol@lsb.com",
                ApprovalSnapshots.decision(1, 1L, "bob", "APPROVED"));

        sync.apply(5L, level2);                // our own call's answer
        sync.apply(5L, level2);                // the approval.leave event with the same change
        sync.apply(5L, ApprovalSnapshots.pending(5L, List.of(1L, 3L), 1, false, "bob@lsb.com"));   // an older event

        verify(events).leaveRequested(any());
        verify(history).save(any());
        assertThat(leave.getCurrentApproverId()).isEqualTo(3L);
    }

    // ---------- approval-check (approval-service asks before the final approval) ----------

    @Test
    void approvalCheck_whenTheBalanceShrankMeanwhile_is409() {
        when(repository.findById(5L)).thenReturn(Optional.of(pendingLeaveOfAlice(false)));
        when(balances.availableIgnoringPending(argThat(e -> e.id() == 2L), eq(annual), eq(2027))).thenReturn(2.0);

        assertThatThrownBy(() -> service.approvalCheck(5L))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Not enough");
    }

    @Test
    void approvalCheck_whenStillFine_passes() {
        when(repository.findById(5L)).thenReturn(Optional.of(pendingLeaveOfAlice(false)));

        service.approvalCheck(5L);
    }

    @Test
    void approvalCheck_ofACancelledLeave_is409() {
        LeaveRequest cancelled = pendingLeaveOfAlice(false);
        cancelled.cancel();
        when(repository.findById(5L)).thenReturn(Optional.of(cancelled));

        assertThatThrownBy(() -> service.approvalCheck(5L)).isInstanceOf(ConflictException.class);
    }

    // ---------- cancel ----------

    @Test
    void cancel_ownPendingRequest_alsoCancelsTheApproval() {
        when(repository.findById(5L)).thenReturn(Optional.of(pendingLeaveOfAlice(false)));

        assertThat(service.cancel(5L, ALICE_TOKEN).status()).isEqualTo(LeaveStatus.CANCELLED);
        verify(approvals).cancel(ApprovalSnapshots.APPROVAL_ID);
    }

    @Test
    void cancel_someoneElsesRequest_is403() {
        when(repository.findById(5L)).thenReturn(Optional.of(pendingLeaveOfAlice(false)));

        assertThatThrownBy(() -> service.cancel(5L, BOB_TOKEN)).isInstanceOf(ForbiddenException.class);
    }
}
