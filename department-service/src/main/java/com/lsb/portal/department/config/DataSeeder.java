package com.lsb.portal.department.config;

import com.lsb.portal.department.entity.Department;
import com.lsb.portal.department.repository.DepartmentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;

// Inserts the starting departments on the first start (empty table only): ids 1 = IT, 2 = HR, 3 = FIN.
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "portal.seed-data", havingValue = "true")
public class DataSeeder implements ApplicationRunner {

    private final DepartmentRepository repository;

    @Override
    public void run(ApplicationArguments args) {
        if (repository.count() > 0) {
            return;
        }
        repository.saveAll(List.of(
                new Department("IT", "Information Technology", "Software and infrastructure"),
                new Department("HR", "Human Resources", "People, hiring and leave policy"),
                new Department("FIN", "Finance", "Accounting and payroll")));
        log.info("Seeded {} departments", repository.count());
    }
}
