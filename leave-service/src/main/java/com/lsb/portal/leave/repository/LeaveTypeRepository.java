package com.lsb.portal.leave.repository;

import com.lsb.portal.leave.entity.LeaveType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LeaveTypeRepository extends JpaRepository<LeaveType, String> {

    List<LeaveType> findByActiveTrueOrderByCode();

    List<LeaveType> findAllByOrderByCode();
}
