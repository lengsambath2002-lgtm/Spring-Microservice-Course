package com.lsb.portal.payroll.service;

import com.lsb.portal.payroll.dto.WorkingDaysBatchRequest;
import com.lsb.portal.payroll.dto.WorkingDaysDto;
import com.lsb.portal.payroll.entity.MonthWorkingDays;
import com.lsb.portal.payroll.exception.BadRequestException;
import com.lsb.portal.payroll.repository.MonthWorkingDaysRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

// bizweb MonthWorkingDaysService: HR sets the working days per month, the policy default fills the gaps
@Service
@RequiredArgsConstructor
public class WorkingDaysService {

    private final MonthWorkingDaysRepository repository;
    private final PayrollPolicyService policies;

    @Transactional(readOnly = true)
    public WorkingDaysDto get(int year, int month) {
        checkMonth(month);
        return repository.findByYearAndMonth(year, month)
                .map(m -> new WorkingDaysDto(year, month, m.getWorkingDays(), true))
                .orElseGet(() -> new WorkingDaysDto(year, month, policies.get().getDefaultWorkingDays(), false));
    }

    // All 12 months of a year, configured or default
    @Transactional(readOnly = true)
    public List<WorkingDaysDto> year(int year) {
        Map<Integer, MonthWorkingDays> set = repository.findByYearOrderByMonth(year).stream()
                .collect(Collectors.toMap(MonthWorkingDays::getMonth, Function.identity()));
        int fallback = policies.get().getDefaultWorkingDays();
        return IntStream.rangeClosed(1, 12)
                .mapToObj(m -> set.containsKey(m)
                        ? new WorkingDaysDto(year, m, set.get(m).getWorkingDays(), true)
                        : new WorkingDaysDto(year, m, fallback, false))
                .toList();
    }

    @Transactional
    public WorkingDaysDto set(int year, int month, int workingDays) {
        checkMonth(month);
        if (workingDays < 1 || workingDays > 31) {
            throw new BadRequestException("Working days must be between 1 and 31");
        }
        MonthWorkingDays m = repository.findByYearAndMonth(year, month)
                .orElseGet(() -> new MonthWorkingDays(year, month, workingDays));
        m.setWorkingDays(workingDays);
        repository.save(m);
        return new WorkingDaysDto(year, month, workingDays, true);
    }

    @Transactional
    public List<WorkingDaysDto> setMany(WorkingDaysBatchRequest request) {
        return request.months().stream().map(i -> set(request.year(), i.month(), i.workingDays())).toList();
    }

    @Transactional
    public WorkingDaysDto reset(int year, int month) {
        checkMonth(month);
        repository.findByYearAndMonth(year, month).ifPresent(repository::delete);
        return new WorkingDaysDto(year, month, policies.get().getDefaultWorkingDays(), false);
    }

    private static void checkMonth(int month) {
        if (month < 1 || month > 12) {
            throw new BadRequestException("month must be 1-12");
        }
    }
}
