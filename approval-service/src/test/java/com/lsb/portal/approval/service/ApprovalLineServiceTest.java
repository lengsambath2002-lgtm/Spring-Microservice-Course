package com.lsb.portal.approval.service;

import com.lsb.portal.approval.dto.ApprovalLineRequest.Step;
import com.lsb.portal.approval.dto.ApprovalLineResponse;
import com.lsb.portal.approval.dto.EmployeeDto;
import com.lsb.portal.approval.entity.ApprovalSettings;
import com.lsb.portal.approval.entity.ApprovalStep;
import com.lsb.portal.approval.entity.RequestType;
import com.lsb.portal.approval.exception.BadRequestException;
import com.lsb.portal.approval.repository.ApprovalStepRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Company: Hana (1, top) ← Bob (2) ← Alice (3); Dara (4) reports to Alice; Eve (5) left the company.
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ApprovalLineServiceTest {

    static final EmployeeDto HANA = new EmployeeDto(1L, "Hana", "hana@lsb.com", "HR", null, true);
    static final EmployeeDto BOB = new EmployeeDto(2L, "Bob", "bob@lsb.com", "Lead", 1L, true);
    static final EmployeeDto ALICE = new EmployeeDto(3L, "Alice", "alice@lsb.com", "Dev", 2L, true);
    static final EmployeeDto DARA = new EmployeeDto(4L, "Dara", "dara@lsb.com", "Dev", 3L, true);
    static final EmployeeDto EVE = new EmployeeDto(5L, "Eve", "eve@lsb.com", "Dev", null, false);

    @Mock ApprovalStepRepository steps;
    @Mock EmployeeLookup employees;
    @Mock ApprovalSettingsService settings;

    ApprovalLineService service;
    ApprovalSettings rules = new ApprovalSettings();

    @BeforeEach
    void setUp() {
        service = new ApprovalLineService(steps, employees, settings);
        when(settings.get()).thenReturn(rules);
        when(settings.type(anyString())).thenReturn(new RequestType("LEAVE", "Leave", "leave-service", null));
        for (EmployeeDto e : List.of(HANA, BOB, ALICE, DARA, EVE)) {
            when(employees.employee(e.id())).thenReturn(Optional.of(e));
        }
        when(employees.employee(99L)).thenReturn(Optional.empty());
        when(steps.findByEmployeeIdAndRequestTypeOrderByLevel(anyLong(), anyString())).thenReturn(List.of());
    }

    @Test
    void noLineSet_isTheManagerChain() {
        ApprovalLineResponse line = service.line(4L, "LEAVE");
        assertThat(line.source()).isEqualTo(ApprovalLineResponse.Source.MANAGER_CHAIN);
        assertThat(line.approvers()).extracting(EmployeeDto::id).containsExactly(3L, 2L, 1L);
    }

    @Test
    void theChain_stopsAtMaxLevels_whichHrSets() {
        rules.setMaxLevels(2);
        assertThat(service.line(4L, "LEAVE").approvers()).extracting(EmployeeDto::id).containsExactly(3L, 2L);
    }

    @Test
    void aLineForTheType_winsOverTheLineForAll() {
        when(steps.findByEmployeeIdAndRequestTypeOrderByLevel(4L, "ALL"))
                .thenReturn(List.of(new ApprovalStep(4L, "ALL", 1, 2L)));
        when(steps.findByEmployeeIdAndRequestTypeOrderByLevel(4L, "OVERTIME"))
                .thenReturn(List.of(new ApprovalStep(4L, "OVERTIME", 1, 1L)));

        ApprovalLineResponse overtime = service.line(4L, "overtime");
        assertThat(overtime.source()).isEqualTo(ApprovalLineResponse.Source.ASSIGNED_FOR_TYPE);
        assertThat(overtime.approvers()).extracting(EmployeeDto::id).containsExactly(1L);

        ApprovalLineResponse leave = service.line(4L, "LEAVE");
        assertThat(leave.source()).isEqualTo(ApprovalLineResponse.Source.ASSIGNED);
        assertThat(leave.approvers()).extracting(EmployeeDto::id).containsExactly(2L);
    }

    @Test
    void deactivatedApprovers_areSkipped_andLevelsRenumbered() {
        when(steps.findByEmployeeIdAndRequestTypeOrderByLevel(4L, "LEAVE")).thenReturn(List.of(
                new ApprovalStep(4L, "LEAVE", 1, 5L), new ApprovalStep(4L, "LEAVE", 2, 1L)));

        ApprovalLineResponse line = service.line(4L, "LEAVE");
        assertThat(line.steps()).singleElement().satisfies(s -> {
            assertThat(s.level()).isEqualTo(1);
            assertThat(s.approver().id()).isEqualTo(1L);
        });
    }

    @Test
    void assign_replacesTheLine() {
        service.assign(4L, "LEAVE", List.of(new Step(2, 1L), new Step(1, 2L)));
        verify(steps).deleteLine(4L, "LEAVE");
        verify(steps).save(org.mockito.ArgumentMatchers.argThat(s -> s.getLevel() == 1 && s.getApproverId() == 2L));
        verify(steps).save(org.mockito.ArgumentMatchers.argThat(s -> s.getLevel() == 2 && s.getApproverId() == 1L));
    }

    @Test
    void assign_refusesBadLines() {
        assertThatThrownBy(() -> service.assign(4L, null, List.of(new Step(1, 4L))))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("own");
        assertThatThrownBy(() -> service.assign(4L, null, List.of(new Step(1, 2L), new Step(3, 1L))))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("gaps");
        assertThatThrownBy(() -> service.assign(4L, null, List.of(new Step(1, 2L), new Step(2, 2L))))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("more than one level");
        assertThatThrownBy(() -> service.assign(4L, null, List.of(new Step(1, 5L))))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("deactivated");
        assertThatThrownBy(() -> service.assign(4L, null, List.of(new Step(1, 99L))))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("does not exist");
        rules.setMaxLevels(1);
        assertThatThrownBy(() -> service.assign(4L, null, List.of(new Step(1, 2L), new Step(2, 1L))))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("at most 1");
        verify(steps, never()).deleteLine(any(), any());
    }

    @Test
    void team_isDirectReports_plusPeopleWhoseLineIAmIn() {
        when(employees.all()).thenReturn(List.of(HANA, BOB, ALICE, DARA, EVE));
        when(steps.findByApproverId(eq(2L))).thenReturn(List.of(new ApprovalStep(4L, "ALL", 1, 2L)));

        assertThat(service.team(BOB)).extracting(EmployeeDto::id).containsExactly(3L, 4L);   // Alice, Dara
    }
}
