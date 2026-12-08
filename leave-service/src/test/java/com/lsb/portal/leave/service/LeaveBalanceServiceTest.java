package com.lsb.portal.leave.service;

import com.lsb.portal.leave.dto.BalanceResponse;
import com.lsb.portal.leave.dto.EmployeeDto;
import com.lsb.portal.leave.entity.LeaveBalance;
import com.lsb.portal.leave.entity.LeavePolicy;
import com.lsb.portal.leave.entity.LeaveRequest;
import com.lsb.portal.leave.entity.LeaveStatus;
import com.lsb.portal.leave.entity.LeaveType;
import com.lsb.portal.leave.entity.SeniorityBonus;
import com.lsb.portal.leave.entity.Shift;
import com.lsb.portal.leave.repository.LeaveBalanceRepository;
import com.lsb.portal.leave.repository.LeaveRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// The annual-leave entitlement rules ported from bizweb, with the policy's default numbers.
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class LeaveBalanceServiceTest {

    @Mock LeaveBalanceRepository balanceRepo;
    @Mock LeaveRequestRepository requests;
    @Mock LeaveTypeService types;
    @Mock LeavePolicyService policies;
    @Mock WorkCalendar calendar;
    @Mock EmployeeLookup employees;

    LeaveBalanceService service;
    LeavePolicy policy = LeavePolicyService.defaults();
    LeaveType annual;
    LeaveType sick;

    @BeforeEach
    void setUp() {
        service = new LeaveBalanceService(balanceRepo, requests, types, policies, calendar, employees);
        annual = new LeaveType("ANNUAL_LEAVE", "Annual Leave");
        annual.setDefaultDays(18);
        annual.setAnnualLeaveRules(true);
        sick = new LeaveType("SICK_LEAVE", "Sick Leave");
        sick.setDefaultDays(7);
        when(policies.get()).thenReturn(policy);
        when(types.list(false)).thenReturn(List.of(annual, sick));
        when(calendar.between(any(), any()))
                .thenReturn(new WorkCalendar.Days(EnumSet.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY), Set.of()));
        when(balanceRepo.findByEmployeeIdAndLeaveTypeCodeAndYear(anyLong(), anyString(), anyInt()))
                .thenReturn(Optional.empty());
        when(requests.findForBalance(any(), any(), any(), any(), any())).thenReturn(List.of());
    }

    static EmployeeDto hired(LocalDate hireDate) {
        return new EmployeeDto(2L, "Alice", "a@lsb.com", null, hireDate, "FULL_TIME");
    }

    @Test
    void partTimeStaff_getTheFixedPartTimeDays() {
        EmployeeDto partTimer = new EmployeeDto(2L, "Alice", "a@lsb.com", null, LocalDate.of(2015, 1, 1), "PART_TIME");
        assertThat(service.calculate(annual, policy, partTimer, 2027)).isEqualTo(12);
        policy.setPartTimeAnnualDays(10);
        assertThat(service.calculate(annual, policy, partTimer, 2027)).isEqualTo(10);
    }

    @Test
    void otherTypes_getTheirDefaultDays() {
        assertThat(service.calculate(sick, policy, hired(LocalDate.of(2015, 1, 1)), 2027)).isEqualTo(7);
    }

    @Test
    void seniorityBonus() {
        assertThat(service.calculate(annual, policy, hired(LocalDate.of(2025, 5, 1)), 2027)).isEqualTo(18);   // 2 years
        assertThat(service.calculate(annual, policy, hired(LocalDate.of(2024, 5, 1)), 2027)).isEqualTo(19);   // 3 years: +1
        assertThat(service.calculate(annual, policy, hired(LocalDate.of(2020, 5, 1)), 2027)).isEqualTo(20);   // 7 years: +2
    }

    @Test
    void seniorityBonus_followsThePolicy() {
        policy.setSeniorityBonuses(List.of(new SeniorityBonus(1, 5)));
        assertThat(service.calculate(annual, policy, hired(LocalDate.of(2025, 5, 1)), 2027)).isEqualTo(23);
    }

    @Test
    void hiredMidYear_earnsMonthByMonth() {
        // Hired Mon 1 Nov 2027: Nov has 22 working days (1.5), Dec has 23 (1.5)
        assertThat(service.calculate(annual, policy, hired(LocalDate.of(2027, 11, 1)), 2027)).isEqualTo(3.0);
        // Hired Mon 15 Nov 2027: Nov 15-30 = 12 working days (0), Dec = 1.5
        assertThat(service.calculate(annual, policy, hired(LocalDate.of(2027, 11, 15)), 2027)).isEqualTo(1.5);
    }

    @Test
    void hiredAfterTheYear_getsNothing() {
        assertThat(service.calculate(annual, policy, hired(LocalDate.of(2028, 1, 3)), 2027)).isZero();
    }

    @Test
    void summary_remainingIsEntitledMinusUsedMinusPending() {
        EmployeeDto alice = new EmployeeDto(2L, "Alice", "a@lsb.com", 1L, LocalDate.of(2026, 1, 5));
        LeaveRequest approved = new LeaveRequest("kc", "ANNUAL_LEAVE", LocalDate.of(2027, 2, 1), Shift.MORNING,
                LocalDate.of(2027, 2, 3), Shift.AFTERNOON, null);
        approved.setDays(3.0);
        LeaveRequest pending = new LeaveRequest("kc", "ANNUAL_LEAVE", LocalDate.of(2027, 3, 1), Shift.MORNING,
                LocalDate.of(2027, 3, 1), Shift.MORNING, null);
        pending.setDays(0.5);
        when(requests.findForBalance(eq(2L), eq("ANNUAL_LEAVE"), eq(Set.of(LeaveStatus.APPROVED)), any(), any()))
                .thenReturn(List.of(approved));
        when(requests.findForBalance(eq(2L), eq("ANNUAL_LEAVE"), eq(Set.of(LeaveStatus.PENDING)), any(), any()))
                .thenReturn(List.of(pending));

        BalanceResponse line = service.summary(alice, 2027).getFirst();

        assertThat(line.entitled()).isEqualTo(18);
        assertThat(line.used()).isEqualTo(3);
        assertThat(line.pending()).isEqualTo(0.5);
        assertThat(line.remaining()).isEqualTo(14.5);
    }

    @Test
    void initialize_keepsWhatHrSetByHand() {
        EmployeeDto alice = new EmployeeDto(2L, "Alice", "a@lsb.com", 1L, LocalDate.of(2020, 1, 5));
        when(employees.all()).thenReturn(List.of(alice));
        LeaveBalance manual = new LeaveBalance(2L, "ANNUAL_LEAVE", 2027, 25);
        manual.setManuallySet(true);
        when(balanceRepo.findByEmployeeIdAndLeaveTypeCodeAndYear(2L, "ANNUAL_LEAVE", 2027)).thenReturn(Optional.of(manual));

        int written = service.initialize(2027);

        assertThat(written).isEqualTo(1);                 // only SICK_LEAVE
        assertThat(manual.getEntitledDays()).isEqualTo(25);
        verify(balanceRepo, never()).save(manual);
    }
}
