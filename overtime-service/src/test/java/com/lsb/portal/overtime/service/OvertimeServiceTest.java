package com.lsb.portal.overtime.service;

import com.lsb.portal.overtime.dto.ApprovalSnapshot;
import com.lsb.portal.overtime.dto.CreateApprovalRequest;
import com.lsb.portal.overtime.dto.CreateOvertimeRequest;
import com.lsb.portal.overtime.dto.EmployeeDto;
import com.lsb.portal.overtime.dto.OvertimeResponse;
import com.lsb.portal.overtime.dto.TimesRequest;
import com.lsb.portal.overtime.entity.DayType;
import com.lsb.portal.overtime.entity.OvertimeCategory;
import com.lsb.portal.overtime.entity.OvertimePolicy;
import com.lsb.portal.overtime.entity.OvertimeRequest;
import com.lsb.portal.overtime.entity.OvertimeStatus;
import com.lsb.portal.overtime.exception.BadRequestException;
import com.lsb.portal.overtime.exception.ConflictException;
import com.lsb.portal.overtime.exception.ForbiddenException;
import com.lsb.portal.overtime.exception.ServiceUnavailableException;
import com.lsb.portal.overtime.repository.OvertimeHistoryRepository;
import com.lsb.portal.overtime.repository.OvertimeRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.PlatformTransactionManager;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class OvertimeServiceTest {

    @Mock OvertimeRequestRepository repository;
    @Mock OvertimeHistoryRepository history;
    @Mock OvertimePolicyService policies;
    @Mock CategoryService categories;
    @Mock LimitService limits;
    @Mock EmployeeLookup employees;
    @Mock CalendarLookup calendars;
    @Mock ScheduleLookup schedules;
    @Mock ApprovalGateway approvals;
    @Mock PlatformTransactionManager transactions;

    OvertimeService service;
    OvertimePolicy policy = new OvertimePolicy();
    OvertimeCategory sw = new OvertimeCategory("SW", "Software", 40, 3, 2.0, 6, 6);

    static final LocalDate TODAY = LocalDate.of(2027, 3, 10);             // Wednesday
    static final LocalDate TUESDAY = LocalDate.of(2027, 3, 9);
    static final LocalDate SATURDAY = LocalDate.of(2027, 3, 13);
    static final EmployeeDto ALICE = new EmployeeDto(3L, "Alice", null, 2L, "FULL_TIME", true);
    static final EmployeeDto BOB = new EmployeeDto(2L, "Bob", null, null, "FULL_TIME", true);
    static final EmployeeDto HANA = new EmployeeDto(1L, "Hana", null, null, "FULL_TIME", true);
    static final Jwt ALICE_JWT = jwt("kc-alice", "alice");
    static final Jwt BOB_JWT = jwt("kc-bob", "bob");
    static final Jwt HANA_JWT = jwt("kc-hana", "hana");

    static Jwt jwt(String sub, String user) {
        return Jwt.withTokenValue("t").header("alg", "none").subject(sub).claim("preferred_username", user).build();
    }

    @BeforeEach
    void setUp() {
        ApprovalSync sync = new ApprovalSync(repository, history, transactions);     // real copy logic
        service = new OvertimeService(repository, history, policies, categories, limits, employees, calendars, schedules,
                approvals, sync);
        when(policies.get()).thenReturn(policy);
        when(policies.today(policy)).thenReturn(TODAY);
        when(employees.me()).thenReturn(ALICE);
        when(categories.categoryFor(anyLong())).thenReturn(sw);
        when(calendars.calendar(anyInt())).thenReturn(new WorkCalendar(EnumSet.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY), Map.of()));
        when(schedules.myWorkEnd()).thenReturn(LocalTime.of(17, 0));
        // approval-service: Alice's line is Bob (2) then Hana (1), cut to the levels we ask for
        when(approvals.create(any())).thenAnswer(i -> {
            CreateApprovalRequest req = i.getArgument(0);
            return snapshot(List.of(2L, 1L).subList(0, Math.min(2, req.levels())), 1);
        });
        when(limits.limitHours(anyLong(), any())).thenReturn(40.0);
        when(repository.findByEmployeeIdAndDateAndStatusIn(anyLong(), any(), any())).thenReturn(List.of());
        when(repository.save(any())).thenAnswer(i -> {
            OvertimeRequest r = i.getArgument(0);
            if (r.getId() == null) r.setId(99L);
            return r;
        });
    }

    static ApprovalSnapshot snapshot(List<Long> line, int level, ApprovalSnapshot.Decision... decisions) {
        boolean hr = level > line.size();
        return new ApprovalSnapshot(70L, "OVERTIME", 7L, 3L, "PENDING", null, line, level,
                hr ? null : line.get(level - 1), null, null, false, hr, List.of(decisions), null);
    }

    static ApprovalSnapshot decided(String status, ApprovalSnapshot.Decision... decisions) {
        return new ApprovalSnapshot(70L, "OVERTIME", 7L, 3L, status, status, List.of(2L, 1L), 2, null, null, null,
                false, false, List.of(decisions), Instant.parse("2027-03-10T10:00:00Z"));
    }

    static ApprovalSnapshot.Decision decision(int level, Long by, String user, String what) {
        return new ApprovalSnapshot.Decision(level, by, user, what, null, Instant.parse("2027-03-10T10:00:00Z"));
    }

    static CreateOvertimeRequest ot(LocalDate day, int fromH, int fromM, int toH, int toM) {
        return new CreateOvertimeRequest(day, LocalTime.of(fromH, fromM), LocalTime.of(toH, toM), "release", null);
    }

    @Test
    void weekdayRequest_getsTheApprovalLine() {
        OvertimeResponse r = service.request(ot(TUESDAY, 17, 30, 19, 30), ALICE_JWT);
        assertThat(r.dayType()).isEqualTo(DayType.WEEKDAY);
        assertThat(r.minutes()).isEqualTo(120);
        assertThat(r.approverIds()).containsExactly(2L, 1L);
        assertThat(r.stage()).isEqualTo("WAITING_MANAGER_LEVEL_1");
    }

    @Test
    void approvalLevels_comeFromThePolicy() {
        policy.setApprovalLevels(1);
        assertThat(service.request(ot(TUESDAY, 17, 30, 19, 30), ALICE_JWT).approverIds()).containsExactly(2L);
    }

    @Test
    void weekday_mustStartAfterTheWorkSchedule() {
        assertThatThrownBy(() -> service.request(ot(TUESDAY, 16, 0, 18, 0), ALICE_JWT))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("17:00");
        policy.setWeekdayMustStartAfterWorkEnd(false);
        assertThat(service.request(ot(TUESDAY, 16, 0, 18, 0), ALICE_JWT).status()).isEqualTo(OvertimeStatus.PENDING);
    }

    @Test
    void weekend_noScheduleCheck_andItsOwnMaximum() {
        assertThat(service.request(ot(SATURDAY, 9, 0, 15, 0), ALICE_JWT).dayType()).isEqualTo(DayType.WEEKEND);
        verify(schedules, never()).myWorkEnd();
    }

    @Test
    void tooFarBackOrAhead_isRefused() {
        assertThatThrownBy(() -> service.request(ot(TODAY.minusDays(31), 9, 0, 11, 0), ALICE_JWT))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("30 days ago");
        assertThatThrownBy(() -> service.request(ot(TODAY.plusDays(61), 9, 0, 11, 0), ALICE_JWT))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("60 days ahead");
    }

    @Test
    void secondRequestTheSameDay_isAConflict_unlessThePolicyAllowsIt() {
        OvertimeRequest existing = new OvertimeRequest();
        existing.setId(5L);
        existing.setTimes(LocalTime.of(17, 30), LocalTime.of(18, 30));
        when(repository.findByEmployeeIdAndDateAndStatusIn(eq(3L), eq(TUESDAY), any())).thenReturn(List.of(existing));

        assertThatThrownBy(() -> service.request(ot(TUESDAY, 19, 0, 20, 0), ALICE_JWT)).isInstanceOf(ConflictException.class);
        policy.setOneRequestPerDay(false);
        assertThat(service.request(ot(TUESDAY, 19, 0, 20, 0), ALICE_JWT).status()).isEqualTo(OvertimeStatus.PENDING);
        assertThatThrownBy(() -> service.request(ot(TUESDAY, 18, 0, 19, 0), ALICE_JWT))
                .isInstanceOf(ConflictException.class).hasMessageContaining("Overlaps");
    }

    @Test
    void monthlyLimit_countsApprovedAndPending() {
        when(limits.minutes(eq(3L), eq(YearMonth.of(2027, 3)), eq(Set.of(OvertimeStatus.PENDING, OvertimeStatus.APPROVED)), any()))
                .thenReturn(39 * 60);
        assertThatThrownBy(() -> service.request(ot(TUESDAY, 17, 30, 19, 30), ALICE_JWT))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("limit 40 h");
        when(limits.limitHours(anyLong(), any())).thenReturn(45.0);            // HR raised Alice's March limit
        assertThat(service.request(ot(TUESDAY, 17, 30, 19, 30), ALICE_JWT).status()).isEqualTo(OvertimeStatus.PENDING);
    }

    OvertimeRequest pending() {
        OvertimeRequest r = new OvertimeRequest();
        r.setId(7L);
        r.setEmployeeKeycloakId("kc-alice");
        r.setEmployeeId(3L);
        r.setDate(TUESDAY);
        r.setDayType(DayType.WEEKDAY);
        r.setTimes(LocalTime.of(17, 30), LocalTime.of(19, 30));
        r.applyApproval(snapshot(List.of(2L, 1L), 1));
        when(repository.findById(7L)).thenReturn(Optional.of(r));
        return r;
    }

    @Test
    void request_startsTheApproval_withThePolicysLevelsAndHrStep() {
        policy.setRequiresHrApproval(true);
        service.request(ot(TUESDAY, 17, 30, 19, 30), ALICE_JWT);
        verify(approvals).create(argThat(c -> "OVERTIME".equals(c.requestType()) && c.referenceId() == 99L
                && c.levels() == 2 && c.hrRequired() && c.employeeId() == 3L));
    }

    @Test
    void request_whenApprovalServiceIsDown_failsAndSavesNothingUseful() {
        doThrow(new ServiceUnavailableException("approval-service is unavailable")).when(approvals).create(any());
        assertThatThrownBy(() -> service.request(ot(TUESDAY, 17, 30, 19, 30), ALICE_JWT))
                .isInstanceOf(ServiceUnavailableException.class);       // the transaction rolls the request back
    }

    @Test
    void decisions_arePassedOn_andTheAnswerCopied() {
        OvertimeRequest r = pending();
        when(approvals.approve(70L, "ok")).thenReturn(snapshot(List.of(2L, 1L), 2, decision(1, 2L, "bob", "APPROVED")));
        OvertimeResponse mid = service.decide(7L, BOB_JWT, false, OvertimeStatus.APPROVED, "ok");
        assertThat(mid.stage()).isEqualTo("WAITING_MANAGER_LEVEL_2");
        assertThat(mid.currentApproverId()).isEqualTo(1L);

        when(approvals.approve(70L, null)).thenReturn(decided("APPROVED", decision(1, 2L, "bob", "APPROVED"),
                decision(2, 1L, "hana", "APPROVED")));
        OvertimeResponse done = service.decide(7L, HANA_JWT, false, OvertimeStatus.APPROVED, null);
        assertThat(done.status()).isEqualTo(OvertimeStatus.APPROVED);
        assertThat(r.getApprovals()).hasSize(2);
        verify(history).save(argThat(h -> "APPROVED_LEVEL_2".equals(h.getAction())));
    }

    @Test
    void approvalServicesRefusal_isPassedOn() {
        pending();
        when(approvals.approve(any(), any())).thenThrow(new ForbiddenException("Not your turn yet"));
        assertThatThrownBy(() -> service.decide(7L, HANA_JWT, false, OvertimeStatus.APPROVED, null))
                .isInstanceOf(ForbiddenException.class).hasMessageContaining("Not your turn");
    }

    @Test
    void rejection_isCopied() {
        pending();
        when(approvals.reject(eq(70L), any())).thenReturn(decided("REJECTED", decision(1, 2L, "bob", "REJECTED")));
        assertThat(service.decide(7L, BOB_JWT, false, OvertimeStatus.REJECTED, "no").status())
                .isEqualTo(OvertimeStatus.REJECTED);
    }

    @Test
    void theSameEventTwice_isWrittenOnce() {
        OvertimeRequest r = pending();
        ApprovalSync sync = new ApprovalSync(repository, history, transactions);
        ApprovalSnapshot level2 = snapshot(List.of(2L, 1L), 2, decision(1, 2L, "bob", "APPROVED"));
        sync.apply(7L, level2);
        sync.apply(7L, level2);
        sync.apply(7L, snapshot(List.of(2L, 1L), 1));            // an older event
        verify(history).save(any());
        assertThat(r.getCurrentApproverId()).isEqualTo(1L);
    }

    @Test
    void approvalCheck_rechecksTheLimit() {
        pending();
        service.approvalCheck(7L);                                  // fits
        when(limits.minutes(eq(3L), any(), eq(Set.of(OvertimeStatus.APPROVED)), eq(7L))).thenReturn(39 * 60);
        assertThatThrownBy(() -> service.approvalCheck(7L))
                .isInstanceOf(ConflictException.class).hasMessageContaining("monthly limit");
    }

    @Test
    void nobodyDecidesTheirOwnRequest() {
        pending();
        assertThatThrownBy(() -> service.decide(7L, ALICE_JWT, true, OvertimeStatus.APPROVED, null))
                .isInstanceOf(ForbiddenException.class);
        verify(approvals, never()).approve(any(), any());
    }

    @Test
    void cancel_alsoCancelsTheApproval() {
        pending();
        assertThat(service.cancel(7L, ALICE_JWT).status()).isEqualTo(OvertimeStatus.CANCELLED);
        verify(approvals).cancel(70L);
    }

    @Test
    void hrChangesTheTimes_withinTheCategoryMaximum() {
        OvertimeRequest r = pending();
        OvertimeResponse changed = service.changeTimes(7L, new TimesRequest(LocalTime.of(17, 30), LocalTime.of(20, 0), "stayed longer"), HANA_JWT);
        assertThat(changed.minutes()).isEqualTo(150);
        assertThat(r.getEndTime()).isEqualTo(LocalTime.of(20, 0));
        assertThatThrownBy(() -> service.changeTimes(7L, new TimesRequest(LocalTime.of(17, 0), LocalTime.of(21, 0), "x"), HANA_JWT))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("at most 3 hours");
    }
}
