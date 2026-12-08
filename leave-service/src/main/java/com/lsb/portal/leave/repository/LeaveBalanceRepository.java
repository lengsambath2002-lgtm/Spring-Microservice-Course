package com.lsb.portal.leave.repository;

import com.lsb.portal.leave.entity.LeaveBalance;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LeaveBalanceRepository extends JpaRepository<LeaveBalance, Long> {

    Optional<LeaveBalance> findByEmployeeIdAndLeaveTypeCodeAndYear(Long employeeId, String leaveTypeCode, int year);

    List<LeaveBalance> findByEmployeeIdAndYearOrderByLeaveTypeCode(Long employeeId, int year);

    List<LeaveBalance> findByYearOrderByEmployeeIdAscLeaveTypeCodeAsc(int year);

    long deleteByYear(int year);
}
