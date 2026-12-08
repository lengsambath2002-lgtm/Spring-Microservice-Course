package com.lsb.portal.payroll.service;

import com.lsb.portal.payroll.dto.EmployeeDto;
import com.lsb.portal.payroll.dto.HolidayDto;
import com.lsb.portal.payroll.dto.OvertimeDto;
import com.lsb.portal.payroll.dto.OvertimePayRequest;
import com.lsb.portal.payroll.dto.OvertimePayResult;
import com.lsb.portal.payroll.dto.OvertimePayResult.EmployeePay;
import com.lsb.portal.payroll.dto.OvertimePayResult.Line;
import com.lsb.portal.payroll.dto.OvertimePayResult.Skipped;
import com.lsb.portal.payroll.dto.SalaryLine;
import com.lsb.portal.payroll.dto.WorkingDaysDto;
import com.lsb.portal.payroll.entity.PayrollPolicy;
import com.lsb.portal.payroll.exception.BadRequestException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

// bizweb SalaryImportService.processSalaryImport: for each salary row, price the employee's APPROVED overtime
// of the period. Employees without approved overtime are left out (as in bizweb) but listed in "skipped".
// Nothing is saved: the salaries only live for this request.
@Service
@RequiredArgsConstructor
public class OvertimePayService {

    private final RemoteData remote;
    private final PayrollPolicyService policies;
    private final WorkingDaysService workingDays;

    public OvertimePayResult calculate(OvertimePayRequest r) {
        LocalDate from = r.from();
        LocalDate to = r.to();
        if (to.isBefore(from)) {
            throw new BadRequestException("to must not be before from");
        }
        PayrollPolicy policy = policies.get();
        if (from.plusDays(policy.getMaxPeriodDays()).isBefore(to)) {
            throw new BadRequestException("The period can be at most " + policy.getMaxPeriodDays()
                    + " days (policy maxPeriodDays)");
        }
        YearMonth salaryMonth = r.salaryYear() != null && r.salaryMonth() != null
                ? YearMonth.of(r.salaryYear(), r.salaryMonth())
                : YearMonth.from(to);
        WorkingDaysDto days = workingDays.get(salaryMonth.getYear(), salaryMonth.getMonthValue());

        List<EmployeeDto> everyone = remote.employees();
        Map<Long, EmployeeDto> byId = everyone.stream().collect(Collectors.toMap(EmployeeDto::id, Function.identity(), (a, b) -> a));
        Map<String, EmployeeDto> byEmail = new HashMap<>();
        everyone.stream().filter(e -> e.email() != null)
                .forEach(e -> byEmail.putIfAbsent(e.email().toLowerCase(Locale.ROOT), e));

        Map<Long, List<OvertimeDto>> overtime = remote.approvedOvertime(from, to).stream()
                .filter(o -> "APPROVED".equals(o.status()))
                .collect(Collectors.groupingBy(OvertimeDto::employeeId));
        Map<LocalDate, String> holidays = new HashMap<>();
        for (int y = from.getYear(); y <= to.getYear(); y++) {
            for (HolidayDto h : remote.holidays(y)) {
                holidays.put(h.date(), h.name());
            }
        }

        List<EmployeePay> employees = new ArrayList<>();
        List<Skipped> skipped = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        int row = 1;
        for (SalaryLine line : r.salaries()) {
            row++;                                                  // row 1 = the header of the file
            EmployeeDto e = find(line.employee(), byId, byEmail);
            if (e == null) {
                skipped.add(new Skipped(row, line.employee(), "employee not found"));
                continue;
            }
            if (!seen.add(e.id())) {
                skipped.add(new Skipped(row, line.employee(), "employee appears twice"));
                continue;
            }
            BigDecimal salary = OvertimePayCalculator.parseSalary(line.salary());
            if (salary == null) {
                skipped.add(new Skipped(row, line.employee(), "invalid salary '" + line.salary() + "'"));
                continue;
            }
            List<OvertimeDto> mine = overtime.getOrDefault(e.id(), List.of());
            if (mine.isEmpty()) {
                skipped.add(new Skipped(row, line.employee(), "no approved overtime in the period"));
                continue;
            }
            BigDecimal rate = OvertimePayCalculator.hourlyRate(salary, days.workingDays(), policy);
            List<Line> lines = mine.stream()
                    .sorted(Comparator.comparing(OvertimeDto::date).thenComparing(OvertimeDto::startTime))
                    .map(o -> OvertimePayCalculator.price(o, holidays.get(o.date()), rate, policy))
                    .toList();
            employees.add(new EmployeePay(row, e.id(), e.fullName(), e.departmentId(), salary, rate, lines,
                    sum(lines, Line::totalHours), sum(lines, Line::paidHours), sum(lines, Line::overtimeFee),
                    sum(lines, Line::mealFee), sum(lines, Line::totalFee)));
        }
        return new OvertimePayResult(from, to, salaryMonth.getYear(), salaryMonth.getMonthValue(), days.workingDays(),
                policy.getCurrency(), employees, skipped,
                sum(employees, EmployeePay::overtimeFee), sum(employees, EmployeePay::mealFee),
                sum(employees, EmployeePay::totalFee));
    }

    // Active employees, for the salary template
    public List<EmployeeDto> activeEmployees() {
        return remote.employees().stream().filter(EmployeeDto::isActive)
                .sorted(Comparator.comparing(EmployeeDto::id)).toList();
    }

    private static EmployeeDto find(String key, Map<Long, EmployeeDto> byId, Map<String, EmployeeDto> byEmail) {
        String k = key == null ? "" : key.trim();
        if (k.contains("@")) {
            return byEmail.get(k.toLowerCase(Locale.ROOT));
        }
        try {
            return byId.get(Long.parseLong(k.endsWith(".0") ? k.substring(0, k.length() - 2) : k));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static <T> BigDecimal sum(List<T> items, Function<T, BigDecimal> f) {
        return items.stream().map(f).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
