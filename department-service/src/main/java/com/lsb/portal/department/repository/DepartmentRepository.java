package com.lsb.portal.department.repository;

import com.lsb.portal.department.entity.Department;
import org.springframework.data.jpa.repository.JpaRepository;

// Spring Data writes the SQL from the method names.
public interface DepartmentRepository extends JpaRepository<Department, Long> {

    boolean existsByCode(String code);                   // used on create

    boolean existsByCodeAndIdNot(String code, Long id);  // used on update: another department with this code?
}
