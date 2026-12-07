package com.lsb.portal.employee.config;

import com.lsb.portal.employee.entity.Employee;
import com.lsb.portal.employee.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

// Inserts the portal's test users on the first start (empty table only).
// The keycloak ids are the fixed user ids in docker/keycloak/company-realm.json,
// so a token for "alice" finds Alice through GET /api/employees/me.
// Department ids 1 = IT, 2 = HR, 3 = FIN come from department-service's DataSeeder.
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "portal.seed-data", havingValue = "true")
public class DataSeeder implements ApplicationRunner {

    private final EmployeeRepository repository;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (repository.count() > 0) {
            return;
        }
        Employee hana = employee("Hana", "Kim", "hana@lsb.com", "HR Manager", 2L,
                "4a4a0000-0000-4000-8000-000000000003", null, LocalDate.of(2020, 3, 1));
        Employee bob = employee("Bob", "Jones", "bob@lsb.com", "Engineering Manager", 1L,
                "b0b00000-0000-4000-8000-000000000002", null, LocalDate.of(2021, 6, 15));
        employee("Alice", "Smith", "alice@lsb.com", "Software Engineer", 1L,
                "a11ce000-0000-4000-8000-000000000001", bob, LocalDate.of(2024, 1, 8));
        employee("Dara", "Sok", "dara@lsb.com", "Accountant", 3L, null, hana, LocalDate.of(2023, 9, 1));
        log.info("Seeded {} employees (Alice reports to Bob)", repository.count());
    }

    private Employee employee(String first, String last, String email, String title, Long departmentId,
                              String keycloakId, Employee manager, LocalDate hireDate) {
        Employee e = new Employee(first, last, email);
        e.setJobTitle(title);
        e.setDepartmentId(departmentId);
        e.setKeycloakId(keycloakId);
        e.setManager(manager);
        e.setHireDate(hireDate);
        return repository.save(e);
    }
}
