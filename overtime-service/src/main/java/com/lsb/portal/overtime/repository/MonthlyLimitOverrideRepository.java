package com.lsb.portal.overtime.repository;

import com.lsb.portal.overtime.entity.MonthlyLimitOverride;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MonthlyLimitOverrideRepository extends JpaRepository<MonthlyLimitOverride, Long> {

    Optional<MonthlyLimitOverride> findByEmployeeIdAndYearAndMonth(Long employeeId, int year, int month);

    List<MonthlyLimitOverride> findByYearAndMonth(int year, int month);
}
