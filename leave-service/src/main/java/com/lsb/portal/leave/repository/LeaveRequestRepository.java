package com.lsb.portal.leave.repository;

import com.lsb.portal.leave.entity.LeaveRequest;
import com.lsb.portal.leave.entity.LeaveStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, Long> {

    List<LeaveRequest> findByEmployeeKeycloakIdOrderByStartDateDesc(String employeeKeycloakId);

    List<LeaveRequest> findByManagerIdAndStatusOrderByStartDate(Long managerId, LeaveStatus status);

    // Two date ranges overlap when each one starts before the other one ends.
    // Only PENDING and APPROVED requests count (rejected/cancelled ones free the days again).
    @Query("""
           select count(l) > 0 from LeaveRequest l
           where l.employeeKeycloakId = :employee
             and l.status in (com.lsb.portal.leave.entity.LeaveStatus.PENDING,
                              com.lsb.portal.leave.entity.LeaveStatus.APPROVED)
             and l.startDate <= :end
             and l.endDate >= :start
           """)
    boolean existsOverlap(@Param("employee") String employeeKeycloakId,
                          @Param("start") LocalDate start,
                          @Param("end") LocalDate end);
}
