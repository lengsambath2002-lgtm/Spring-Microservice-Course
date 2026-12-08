package com.lsb.portal.attendance.repository;

import com.lsb.portal.attendance.entity.AttendancePolicy;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AttendancePolicyRepository extends JpaRepository<AttendancePolicy, Long> {
}
