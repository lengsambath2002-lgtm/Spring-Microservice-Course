package com.lsb.portal.payroll.service;

import com.lsb.portal.payroll.dto.EmployeeDto;
import com.lsb.portal.payroll.dto.HolidayDto;
import com.lsb.portal.payroll.dto.OvertimeDto;
import com.lsb.portal.payroll.dto.OvertimePayRequest;
import com.lsb.portal.payroll.dto.OvertimePayResult;
import com.lsb.portal.payroll.dto.SalaryLine;
import com.lsb.portal.payroll.dto.WorkingDaysDto;
import com.lsb.portal.payroll.entity.PayrollPolicy;
import com.lsb.portal.payroll.exception.BadRequestException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class OvertimePayServiceTest {

    static final LocalDate FROM = LocalDate.of(2027, 3, 16);
    static final LocalDate TO = LocalDate.of(2027, 4, 15);

    @Mock RemoteData remote;
    @Mock PayrollPolicyService policies;
    @Mock WorkingDaysService workingDays;

    OvertimePayService service;

    static OvertimeDto ot(long id, long employee, LocalDate day, String type, int minutes) {
        return new OvertimeDto(id, employee, "x", day, LocalTime.of(9, 0), LocalTime.of(9, 0).plusMinutes(minutes),
                minutes, type, "SW", "work", null, "APPROVED");
    }

    @BeforeEach
    void setUp() {
        service = new OvertimePayService(remote, policies, workingDays);
        when(policies.get()).thenReturn(new PayrollPolicy());
        when(workingDays.get(2027, 4)).thenReturn(new WorkingDaysDto(2027, 4, 22, false));
        when(workingDays.get(2027, 3)).thenReturn(new WorkingDaysDto(2027, 3, 20, true));
        when(remote.employees()).thenReturn(List.of(
                new EmployeeDto(3L, "Alice", "alice@lsb.com", 10L, "Dev", true),
                new EmployeeDto(2L, "Bob", "bob@lsb.com", 10L, "Lead", true)));
        when(remote.approvedOvertime(FROM, TO)).thenReturn(List.of(
                ot(1, 3, LocalDate.of(2027, 4, 13), "HOLIDAY", 300),
                ot(2, 3, LocalDate.of(2027, 3, 17), "WEEKDAY", 120)));
        when(remote.holidays(anyInt())).thenReturn(List.of(new HolidayDto(1L, LocalDate.of(2027, 4, 13), "Khmer New Year")));
    }

    @Test
    void pricesEachEmployeesApprovedOvertime_andReportsTheRest() {
        OvertimePayResult r = service.calculate(new OvertimePayRequest(FROM, TO, null, null, List.of(
                new SalaryLine("3", "$880"),
                new SalaryLine("bob@lsb.com", "900"),             // no overtime
                new SalaryLine("99", "500"),                      // unknown
                new SalaryLine("alice@lsb.com", "880"),           // twice
                new SalaryLine("abc", "x"))));

        assertThat(r.workingDays()).isEqualTo(22);                // the month of "to"
        assertThat(r.employees()).singleElement().satisfies(e -> {
            assertThat(e.employeeId()).isEqualTo(3L);
            assertThat(e.lines()).extracting(OvertimePayResult.Line::overtimeId).containsExactly(2L, 1L);   // by date
            assertThat(e.overtimeFee()).isEqualByComparingTo("65.00");      // 15 (weekday 2 h) + 50 (holiday 5 h)
            assertThat(e.mealFee()).isEqualByComparingTo("7.00");           // 2 + 5 (Khmer New Year)
            assertThat(e.totalFee()).isEqualByComparingTo("72.00");
        });
        assertThat(r.totalFee()).isEqualByComparingTo("72.00");
        assertThat(r.skipped()).extracting(OvertimePayResult.Skipped::reason).containsExactly(
                "no approved overtime in the period", "employee not found", "employee appears twice",
                "employee not found");
        assertThat(r.skipped()).extracting(OvertimePayResult.Skipped::row).containsExactly(3, 4, 5, 6);
    }

    @Test
    void theSalaryMonthCanBeChosen() {
        OvertimePayResult r = service.calculate(new OvertimePayRequest(FROM, TO, 2027, 3, List.of(new SalaryLine("3", "800"))));
        assertThat(r.workingDays()).isEqualTo(20);
        verify(workingDays).get(2027, 3);
    }

    @Test
    void invalidSalary_isSkippedWithTheReason() {
        OvertimePayResult r = service.calculate(new OvertimePayRequest(FROM, TO, null, null, List.of(new SalaryLine("3", "-10"))));
        assertThat(r.employees()).isEmpty();
        assertThat(r.skipped().getFirst().reason()).contains("invalid salary");
    }

    @Test
    void badPeriods_are400() {
        assertThatThrownBy(() -> service.calculate(new OvertimePayRequest(TO, FROM, null, null, List.of(new SalaryLine("3", "1")))))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.calculate(new OvertimePayRequest(FROM, FROM.plusDays(100), null, null,
                List.of(new SalaryLine("3", "1"))))).isInstanceOf(BadRequestException.class);
    }
}
