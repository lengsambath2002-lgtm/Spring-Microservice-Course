package com.lsb.portal.employee.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

// One row in the "employee" table (topics 3, 4: JPA/Hibernate + Spring Data JPA).
// No @Data on entities: its equals/hashCode/toString use every field, and toString()
// would follow the lazy "manager" relation (see docs/JPA-Hibernate.md).
@Entity
@Table(name = "employee")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)   // JPA needs it; protected so our code can't call it
public class Employee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)   // Postgres generates the id
    @Setter(AccessLevel.NONE)                             // never set the id by hand
    private Long id;

    // Links the logged-in user to the employee: the JWT "sub" claim = the Keycloak user id (topic 17)
    @Column(name = "keycloak_id", unique = true, length = 36)
    private String keycloakId;

    @Column(nullable = false, length = 50)
    private String firstName;

    @Column(nullable = false, length = 50)
    private String lastName;

    @Column(nullable = false, unique = true, length = 100)
    private String email;

    @Column(length = 100)
    private String jobTitle;

    private LocalDate hireDate;

    // ID only: the department lives in department-service (another database), so no @ManyToOne
    @Column(name = "department_id")
    private Long departmentId;

    // Same table, so a real relation: the column manager_id points to employee.id
    @ManyToOne(fetch = FetchType.LAZY)        // don't load the manager unless we ask for it
    @JoinColumn(name = "manager_id")          // nullable: the CEO has no manager
    private Employee manager;

    // ---- HR profile (ported from bizweb HRMS "users") ----

    @Column(length = 30)
    private String phone;

    @Column(length = 10)
    private String gender;

    private LocalDate dateOfBirth;

    @Column(length = 100)
    private String localName;                 // name in the local script (bizweb: khmerName / koreanName)

    @Column(length = 100)
    private String education;

    // FULL_TIME / PART_TIME: leave-service gives part-time staff a different annual leave
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private WorkType workType = WorkType.FULL_TIME;

    @Column(length = 50)
    private String contractType;              // e.g. PERMANENT, FIXED_TERM, PROBATION

    private LocalDate contractStart;

    private LocalDate contractEnd;

    @Column(length = 500)
    private String remark;

    // Leavers are deactivated, not deleted: their leave history still points to them
    private Boolean active = true;

    public boolean isActive() {
        return !Boolean.FALSE.equals(active);
    }

    public WorkType getWorkType() {
        return workType == null ? WorkType.FULL_TIME : workType;
    }

    public Employee(String firstName, String lastName, String email) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
    }

    public String getFullName() {
        return firstName + " " + lastName;
    }
}
