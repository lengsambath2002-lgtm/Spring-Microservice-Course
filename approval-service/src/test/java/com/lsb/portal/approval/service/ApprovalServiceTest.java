package com.lsb.portal.approval.service;

import com.lsb.portal.approval.dto.ApprovalLineResponse;
import com.lsb.portal.approval.dto.ApprovalResponse;
import com.lsb.portal.approval.dto.CreateApprovalRequest;
import com.lsb.portal.approval.dto.EmployeeDto;
import com.lsb.portal.approval.entity.Approval;
import com.lsb.portal.approval.entity.ApprovalSettings;
import com.lsb.portal.approval.entity.ApprovalStatus;
import com.lsb.portal.approval.entity.Approver;
import com.lsb.portal.approval.entity.RequestType;
import com.lsb.portal.approval.exception.ConflictException;
import com.lsb.portal.approval.exception.ForbiddenException;
import com.lsb.portal.approval.messaging.ApprovalChangedEvent;
import com.lsb.portal.approval.messaging.ApprovalEventPublisher;
import com.lsb.portal.approval.repository.ApprovalRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Alice (3) asks; her line is Bob (2) then Hana (1). Hana is also HR.
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ApprovalServiceTest {

    static final EmployeeDto HANA = new EmployeeDto(1L, "Hana", "hana@lsb.com", "HR", null, true);
    static final EmployeeDto BOB = new EmployeeDto(2L, "Bob", "bob@lsb.com", "Lead", 1L, true);
    static final EmployeeDto ALICE = new EmployeeDto(3L, "Alice", "alice@lsb.com", "Dev", 2L, true);
    static final EmployeeDto CAROL = new EmployeeDto(6L, "Carol", "carol@lsb.com", "Lead", null, true);
    static final Jwt ALICE_JWT = jwt("kc-alice", "alice");
    static final Jwt BOB_JWT = jwt("kc-bob", "bob");
    static final Jwt HANA_JWT = jwt("kc-hana", "hana");
    static final Jwt CAROL_JWT = jwt("kc-carol", "carol");

    @Mock ApprovalRepository repository;
    @Mock ApprovalLineService lines;
    @Mock ApprovalSettingsService settings;
    @Mock EmployeeLookup employees;
    @Mock SourceCheck sourceCheck;
    @Mock ApprovalEventPublisher events;

    ApprovalService service;
    ApprovalSettings rules = new ApprovalSettings();
    RequestType leave = new RequestType("LEAVE", "Leave", "leave-service", "/api/leaves/{id}/approval-check");

    static Jwt jwt(String sub, String user) {
        return Jwt.withTokenValue("t").header("alg", "none").subject(sub).claim("preferred_username", user).build();
    }

    @BeforeEach
    void setUp() {
        service = new ApprovalService(repository, lines, settings, employees, sourceCheck, events);
        when(settings.get()).thenReturn(rules);
        when(settings.activeType("LEAVE")).thenReturn(leave);
        when(settings.type("LEAVE")).thenReturn(leave);
        when(employees.employee(3L)).thenReturn(Optional.of(ALICE));
        when(lines.line(3L, "LEAVE")).thenReturn(new ApprovalLineResponse(3L, "LEAVE",
                ApprovalLineResponse.Source.MANAGER_CHAIN,
                List.of(new ApprovalLineResponse.Step(1, BOB), new ApprovalLineResponse.Step(2, HANA))));
        when(repository.findByRequestTypeAndReferenceId(any(), any())).thenReturn(Optional.empty());
        when(repository.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    static CreateApprovalRequest create(int levels, boolean hr) {
        return new CreateApprovalRequest("LEAVE", 40L, 3L, "kc-alice", levels, hr, "Annual leave");
    }

    Approval pending(boolean hrRequired) {
        Approval a = new Approval();
        a.setId(70L);
        a.setRequestType("LEAVE");
        a.setReferenceId(40L);
        a.setEmployeeId(3L);
        a.setEmployeeKeycloakId("kc-alice");
        a.start(List.of(new Approver(2L, "Bob", "bob@lsb.com"), new Approver(1L, "Hana", "hana@lsb.com")), hrRequired);
        when(repository.findById(70L)).thenReturn(Optional.of(a));
        return a;
    }

    // ---------- create ----------

    @Test
    void create_usesTheLine_cutToTheOwnersLevels_andPublishes() {
        when(employees.me()).thenReturn(ALICE);

        ApprovalResponse r = service.create(create(1, true), ALICE_JWT, false);

        assertThat(r.approverIds()).containsExactly(2L);
        assertThat(r.currentApproverEmail()).isEqualTo("bob@lsb.com");
        assertThat(r.hrRequired()).isTrue();
        assertThat(r.employeeName()).isEqualTo("Alice");
        ArgumentCaptor<ApprovalChangedEvent> event = ArgumentCaptor.forClass(ApprovalChangedEvent.class);
        verify(events).changed(event.capture());
        assertThat(event.getValue().action()).isEqualTo("CREATED");
    }

    @Test
    void create_again_returnsTheSameApproval() {
        Approval existing = pending(false);
        when(repository.findByRequestTypeAndReferenceId("LEAVE", 40L)).thenReturn(Optional.of(existing));

        assertThat(service.create(create(2, false), ALICE_JWT, false).id()).isEqualTo(70L);
        verify(repository, never()).save(any());
        verify(events, never()).changed(any());
    }

    @Test
    void create_forSomeoneElse_needsManagerOrHr() {
        assertThatThrownBy(() -> service.create(create(2, false), BOB_JWT, false)).isInstanceOf(ForbiddenException.class);
        assertThat(service.create(create(2, false), HANA_JWT, true).approverIds()).containsExactly(2L, 1L);
    }

    @Test
    void create_withSomeoneElsesEmployeeId_is403() {
        when(employees.me()).thenReturn(CAROL);
        assertThatThrownBy(() -> service.create(create(2, false), ALICE_JWT, false)).isInstanceOf(ForbiddenException.class);
    }

    // ---------- decide ----------

    @Test
    void levelsDecideInTurn_andTheFinalStepAsksTheOwningService() {
        Approval a = pending(false);
        when(employees.me()).thenReturn(HANA);
        assertThatThrownBy(() -> service.decide(70L, HANA_JWT, false, ApprovalStatus.APPROVED, null))
                .isInstanceOf(ForbiddenException.class).hasMessageContaining("Not your turn");

        when(employees.me()).thenReturn(BOB);
        ApprovalResponse mid = service.decide(70L, BOB_JWT, false, ApprovalStatus.APPROVED, "ok");
        assertThat(mid.currentApproverId()).isEqualTo(1L);
        verify(sourceCheck, never()).requireApprovable(any(), any());

        when(employees.me()).thenReturn(HANA);
        ApprovalResponse done = service.decide(70L, HANA_JWT, false, ApprovalStatus.APPROVED, null);
        assertThat(done.status()).isEqualTo(ApprovalStatus.APPROVED);
        verify(sourceCheck).requireApprovable(leave, a);
    }

    @Test
    void whenTheOwningServiceSaysNo_nothingChanges() {
        Approval a = pending(false);
        a.approveCurrentLevel(2L, "bob", null);
        when(employees.me()).thenReturn(HANA);
        doThrow(new ConflictException("Not enough Annual leave left")).when(sourceCheck).requireApprovable(any(), any());

        assertThatThrownBy(() -> service.decide(70L, HANA_JWT, false, ApprovalStatus.APPROVED, null))
                .isInstanceOf(ConflictException.class).hasMessageContaining("Not enough");
        assertThat(a.isPending()).isTrue();
        verify(events, never()).changed(any());
    }

    @Test
    void rejection_needsNoCheck() {
        pending(false);
        when(employees.me()).thenReturn(BOB);
        assertThat(service.decide(70L, BOB_JWT, false, ApprovalStatus.REJECTED, "no").status())
                .isEqualTo(ApprovalStatus.REJECTED);
        verify(sourceCheck, never()).requireApprovable(any(), any());
    }

    @Test
    void hr_decidesAnyStage_onlyIfTheSettingAllowsIt() {
        pending(false);
        when(employees.me()).thenReturn(CAROL);                    // HR, not in the line
        rules.setHrCanDecideAnyStage(false);
        assertThatThrownBy(() -> service.decide(70L, CAROL_JWT, true, ApprovalStatus.APPROVED, null))
                .isInstanceOf(ForbiddenException.class).hasMessageContaining("HR decides once");

        rules.setHrCanDecideAnyStage(true);
        ApprovalResponse r = service.decide(70L, CAROL_JWT, true, ApprovalStatus.APPROVED, null);
        assertThat(r.status()).isEqualTo(ApprovalStatus.APPROVED);
        assertThat(r.decisions().getFirst().level()).isZero();
    }

    @Test
    void nobodyDecidesTheirOwn_andDecidedIs409() {
        Approval a = pending(false);
        assertThatThrownBy(() -> service.decide(70L, ALICE_JWT, true, ApprovalStatus.APPROVED, null))
                .isInstanceOf(ForbiddenException.class);
        a.cancel();
        assertThatThrownBy(() -> service.decide(70L, BOB_JWT, false, ApprovalStatus.APPROVED, null))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void cancel_onlyByTheEmployee() {
        pending(false);
        assertThatThrownBy(() -> service.cancel(70L, BOB_JWT)).isInstanceOf(ForbiddenException.class);
        assertThat(service.cancel(70L, ALICE_JWT).status()).isEqualTo(ApprovalStatus.CANCELLED);
    }
}
