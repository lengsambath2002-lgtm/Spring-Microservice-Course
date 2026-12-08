package com.lsb.portal.payroll.config;

import com.lsb.portal.payroll.entity.PayrollPolicy;
import com.lsb.portal.payroll.repository.PayrollPolicyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

// First start only: the bizweb numbers as the starting policy. After that HR owns it.
@Slf4j
@Component
@RequiredArgsConstructor
public class PayrollSettingsSeeder implements ApplicationRunner {

    private final PayrollPolicyRepository policies;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!policies.existsById(PayrollPolicy.ID)) {
            policies.save(new PayrollPolicy());
            log.info("Seeded the payroll policy with the bizweb defaults");
        }
    }
}
