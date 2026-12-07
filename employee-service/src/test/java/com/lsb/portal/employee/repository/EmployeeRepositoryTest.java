package com.lsb.portal.employee.repository;

import com.lsb.portal.employee.entity.Employee;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import static com.lsb.portal.employee.repository.EmployeeRepository.inDepartment;
import static com.lsb.portal.employee.repository.EmployeeRepository.nameContains;
import static org.assertj.core.api.Assertions.assertThat;

// Topic 5: @DataJpaTest starts only JPA + an in-memory H2 database, and rolls back after each test.
@DataJpaTest
class EmployeeRepositoryTest {

    @Autowired
    EmployeeRepository repository;

    Employee bob;

    @BeforeEach
    void setUp() {
        bob = save("Bob", "Jones", "bob@lsb.com", 1L, "kc-bob", null);
        save("Alice", "Smith", "alice@lsb.com", 1L, "kc-alice", bob);
        save("Dara", "Sok", "dara@lsb.com", 3L, null, null);
    }

    @Test
    void findByKeycloakId_returnsTheLinkedEmployee() {
        assertThat(repository.findByKeycloakId("kc-alice"))
                .get().extracting(Employee::getFirstName).isEqualTo("Alice");
        assertThat(repository.findByKeycloakId("unknown")).isEmpty();
    }

    @Test
    void search_filtersByDepartmentAndName() {
        Page<Employee> it = repository.findAll(inDepartment(1L).and(nameContains(null)), PageRequest.of(0, 10));
        assertThat(it.getTotalElements()).isEqualTo(2);

        Page<Employee> ali = repository.findAll(inDepartment(null).and(nameContains("ALI")), PageRequest.of(0, 10));
        assertThat(ali.getContent()).extracting(Employee::getEmail).containsExactly("alice@lsb.com");
    }

    @Test
    void search_pages() {
        Page<Employee> page = repository.findAll(inDepartment(null), PageRequest.of(0, 2));
        assertThat(page.getContent()).hasSize(2);
        assertThat(page.getTotalPages()).isEqualTo(2);
    }

    @Test
    void existsByManagerId() {
        assertThat(repository.existsByManagerId(bob.getId())).isTrue();
    }

    private Employee save(String first, String last, String email, Long dept, String kc, Employee manager) {
        Employee e = new Employee(first, last, email);
        e.setDepartmentId(dept);
        e.setKeycloakId(kc);
        e.setManager(manager);
        return repository.save(e);
    }
}
