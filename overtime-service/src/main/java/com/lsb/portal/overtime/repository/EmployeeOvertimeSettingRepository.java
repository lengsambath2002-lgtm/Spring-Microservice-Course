package com.lsb.portal.overtime.repository;

import com.lsb.portal.overtime.entity.EmployeeOvertimeSetting;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmployeeOvertimeSettingRepository extends JpaRepository<EmployeeOvertimeSetting, Long> {

    boolean existsByCategoryCode(String categoryCode);
}
