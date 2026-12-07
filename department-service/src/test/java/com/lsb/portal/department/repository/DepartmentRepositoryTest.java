package com.lsb.portal.department.repository;

import com.lsb.portal.department.entity.Department;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Topic 5: @DataJpaTest = JPA + in-memory H2 only, rolled back after each test.
@DataJpaTest
class DepartmentRepositoryTest {

    @Autowired
    DepartmentRepository repository;

    @Test
    void existsByCode() {
        repository.save(new Department("IT", "Information Technology", null));

        assertThat(repository.existsByCode("IT")).isTrue();
        assertThat(repository.existsByCode("HR")).isFalse();
    }

    @Test
    void existsByCodeAndIdNot_ignoresTheDepartmentItself() {
        Department it = repository.save(new Department("IT", "Information Technology", null));
        Department hr = repository.save(new Department("HR", "Human Resources", null));

        assertThat(repository.existsByCodeAndIdNot("IT", it.getId())).isFalse();   // renaming IT to IT is fine
        assertThat(repository.existsByCodeAndIdNot("IT", hr.getId())).isTrue();   // HR can't take the code IT
    }

    @Test
    void codeIsUniqueInTheDatabase() {
        repository.saveAndFlush(new Department("IT", "One", null));

        assertThatThrownBy(() -> repository.saveAndFlush(new Department("IT", "Two", null)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
