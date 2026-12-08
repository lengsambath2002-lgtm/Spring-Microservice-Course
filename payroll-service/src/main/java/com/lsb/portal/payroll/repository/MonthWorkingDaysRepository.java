package com.lsb.portal.payroll.repository;

import com.lsb.portal.payroll.entity.MonthWorkingDays;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MonthWorkingDaysRepository extends JpaRepository<MonthWorkingDays, Long> {

    Optional<MonthWorkingDays> findByYearAndMonth(int year, int month);

    List<MonthWorkingDays> findByYearOrderByMonth(int year);
}
