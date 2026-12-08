package com.lsb.portal.approval.repository;

import com.lsb.portal.approval.entity.ApprovalStep;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ApprovalStepRepository extends JpaRepository<ApprovalStep, Long> {

    List<ApprovalStep> findByEmployeeIdAndRequestTypeOrderByLevel(Long employeeId, String requestType);

    List<ApprovalStep> findByApproverId(Long approverId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from ApprovalStep s where s.employeeId = :employeeId and s.requestType = :requestType")
    void deleteLine(Long employeeId, String requestType);
}
