package com.lsb.portal.leave.repository;

import com.lsb.portal.leave.entity.LeaveRequest;
import com.lsb.portal.leave.entity.LeaveStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, Long> {

    List<LeaveRequest> findByEmployeeKeycloakIdOrderByStartDateDesc(String employeeKeycloakId);

    // Requests waiting for THIS manager (whoever's turn it is in the approval line)
    List<LeaveRequest> findByCurrentApproverIdAndStatusOrderByStartDate(Long currentApproverId, LeaveStatus status);

    List<LeaveRequest> findByAwaitingHrTrueAndStatusOrderByStartDate(LeaveStatus status);

    // PENDING / APPROVED requests of one employee that touch [start, end] (same days).
    // Whether the half days really overlap is checked in Java (see WorkCalendar).
    @Query("""
           select l from LeaveRequest l
           where l.employeeKeycloakId = :employee
             and l.status in (com.lsb.portal.leave.entity.LeaveStatus.PENDING,
                              com.lsb.portal.leave.entity.LeaveStatus.APPROVED)
             and l.startDate <= :end
             and l.endDate >= :start
           """)
    List<LeaveRequest> findActiveTouching(@Param("employee") String employeeKeycloakId,
                                          @Param("start") LocalDate start,
                                          @Param("end") LocalDate end);

    // Leave of one employee and type that counts against the given year (by start date)
    @Query("""
           select l from LeaveRequest l
           where l.employeeId = :employeeId
             and l.leaveTypeCode = :type
             and l.status in :statuses
             and l.startDate >= :from and l.startDate <= :to
           """)
    List<LeaveRequest> findForBalance(@Param("employeeId") Long employeeId,
                                      @Param("type") String leaveTypeCode,
                                      @Param("statuses") Collection<LeaveStatus> statuses,
                                      @Param("from") LocalDate from,
                                      @Param("to") LocalDate to);

    // HR overview: every request that touches the window [from, to]
    List<LeaveRequest> findByStartDateLessThanEqualAndEndDateGreaterThanEqualOrderByStartDateDesc(LocalDate to,
                                                                                                  LocalDate from);

    boolean existsByLeaveTypeCode(String leaveTypeCode);
}
