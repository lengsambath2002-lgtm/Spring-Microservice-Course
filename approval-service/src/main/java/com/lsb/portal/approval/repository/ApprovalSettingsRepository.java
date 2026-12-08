package com.lsb.portal.approval.repository;

import com.lsb.portal.approval.entity.ApprovalSettings;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApprovalSettingsRepository extends JpaRepository<ApprovalSettings, Long> {
}
