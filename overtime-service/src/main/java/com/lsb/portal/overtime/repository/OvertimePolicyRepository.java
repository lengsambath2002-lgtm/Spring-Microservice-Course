package com.lsb.portal.overtime.repository;

import com.lsb.portal.overtime.entity.OvertimePolicy;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OvertimePolicyRepository extends JpaRepository<OvertimePolicy, Long> {
}
