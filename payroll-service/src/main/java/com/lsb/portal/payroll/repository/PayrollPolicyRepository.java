package com.lsb.portal.payroll.repository;

import com.lsb.portal.payroll.entity.PayrollPolicy;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PayrollPolicyRepository extends JpaRepository<PayrollPolicy, Long> {
}
