package com.lsb.portal.approval.repository;

import com.lsb.portal.approval.entity.Approval;
import com.lsb.portal.approval.entity.ApprovalStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ApprovalRepository extends JpaRepository<Approval, Long> {

    Optional<Approval> findByRequestTypeAndReferenceId(String requestType, Long referenceId);

    List<Approval> findByCurrentApproverIdAndStatusOrderByCreatedAt(Long approverId, ApprovalStatus status);

    List<Approval> findByAwaitingHrTrueAndStatusOrderByCreatedAt(ApprovalStatus status);

    List<Approval> findByEmployeeKeycloakIdOrderByCreatedAtDesc(String keycloakId);

    List<Approval> findByStatusOrderByCreatedAt(ApprovalStatus status);
}
