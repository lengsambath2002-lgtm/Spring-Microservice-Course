package com.lsb.portal.leave.repository;

import com.lsb.portal.leave.entity.LeaveHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LeaveHistoryRepository extends JpaRepository<LeaveHistory, Long> {

    List<LeaveHistory> findByLeaveIdOrderByAtAscIdAsc(Long leaveId);
}
