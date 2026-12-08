package com.lsb.portal.attendance.repository;

import com.lsb.portal.attendance.entity.EmployeeAttendanceSetting;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmployeeAttendanceSettingRepository extends JpaRepository<EmployeeAttendanceSetting, Long> {

    boolean existsByScheduleId(Long scheduleId);
}
