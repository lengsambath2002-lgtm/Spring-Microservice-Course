package com.lsb.portal.overtime.repository;

import com.lsb.portal.overtime.entity.OvertimeRequest;
import com.lsb.portal.overtime.entity.OvertimeStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface OvertimeRequestRepository extends JpaRepository<OvertimeRequest, Long> {

    List<OvertimeRequest> findByEmployeeIdAndDateBetweenOrderByDateDescStartTimeDesc(Long employeeId, LocalDate from, LocalDate to);

    List<OvertimeRequest> findByEmployeeIdAndDateAndStatusIn(Long employeeId, LocalDate date, Collection<OvertimeStatus> statuses);

    List<OvertimeRequest> findByEmployeeIdAndStatusInAndDateBetween(Long employeeId, Collection<OvertimeStatus> statuses,
                                                                   LocalDate from, LocalDate to);

    List<OvertimeRequest> findByStatusInAndDateBetween(Collection<OvertimeStatus> statuses, LocalDate from, LocalDate to);

    List<OvertimeRequest> findByCurrentApproverIdAndStatusOrderByDate(Long approverId, OvertimeStatus status);

    List<OvertimeRequest> findByAwaitingHrTrueAndStatusOrderByDate(OvertimeStatus status);

    List<OvertimeRequest> findByDateBetweenOrderByDateDescStartTimeDesc(LocalDate from, LocalDate to);

    boolean existsByCategoryCode(String categoryCode);
}
