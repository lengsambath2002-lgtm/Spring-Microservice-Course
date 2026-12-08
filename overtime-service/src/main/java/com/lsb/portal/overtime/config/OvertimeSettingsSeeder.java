package com.lsb.portal.overtime.config;

import com.lsb.portal.overtime.entity.OvertimeCategory;
import com.lsb.portal.overtime.repository.OvertimeCategoryRepository;
import com.lsb.portal.overtime.service.OvertimePolicyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

// First start only: bizweb's numbers as editable data. Nothing runs again once the tables have rows.
@Slf4j
@Component
@RequiredArgsConstructor
public class OvertimeSettingsSeeder implements ApplicationRunner {

    private final OvertimeCategoryRepository categories;
    private final OvertimePolicyService policies;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (categories.count() == 0) {
            categories.save(new OvertimeCategory("SW", "Software engineers", 40, 3, 2.0, 6, 6));
            categories.save(new OvertimeCategory("NON_SW", "Other staff", 12, 3, 2.0, 5, 5));
            log.info("Seeded the default overtime categories");
        }
        policies.get();
    }
}
