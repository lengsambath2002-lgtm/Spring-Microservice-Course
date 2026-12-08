package com.lsb.portal.employee.repository;

import com.lsb.portal.employee.entity.Employee;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;

// Spring Data writes the SQL from the method names (topic 4).
// JpaSpecificationExecutor adds findAll(Specification, Pageable) for the directory filters.
public interface EmployeeRepository extends JpaRepository<Employee, Long>, JpaSpecificationExecutor<Employee> {

    Optional<Employee> findByKeycloakId(String keycloakId);   // GET /api/employees/me

    boolean existsByEmail(String email);

    boolean existsByEmailAndIdNot(String email, Long id);

    boolean existsByManagerId(Long managerId);                 // can't delete someone who still manages people

    List<Employee> findByManagerId(Long managerId);            // direct reports (GET /api/employees/me/team)

    static Specification<Employee> isActive(Boolean active) {
        return (root, query, cb) -> {
            if (active == null) {
                return null;
            }
            // rows created before the "active" column existed have null = active
            return active
                    ? cb.or(cb.isNull(root.get("active")), cb.isTrue(root.get("active")))
                    : cb.isFalse(root.get("active"));
        };
    }

    // ---- filters for the directory, combined only when the parameter is given ----

    static Specification<Employee> inDepartment(Long departmentId) {
        return (root, query, cb) -> departmentId == null
                ? null                                                   // null = "no filter"
                : cb.equal(root.get("departmentId"), departmentId);
    }

    static Specification<Employee> nameContains(String name) {
        return (root, query, cb) -> {
            if (name == null || name.isBlank()) {
                return null;
            }
            String pattern = "%" + name.trim().toLowerCase() + "%";
            return cb.or(
                    cb.like(cb.lower(root.get("firstName")), pattern),
                    cb.like(cb.lower(root.get("lastName")), pattern));
        };
    }
}
