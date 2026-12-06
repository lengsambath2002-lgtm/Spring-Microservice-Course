package com.lsb.portal.department.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// One row in the "department" table. Hibernate creates the table (ddl-auto: update).
// No @Data on entities: its equals/hashCode/toString use every field (see docs/JPA-Hibernate.md).
@Entity
@Table(name = "department")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)   // JPA needs it; protected so our code can't call it
public class Department {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)   // Postgres generates the id
    @Setter(AccessLevel.NONE)                             // never set the id by hand
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String code;                                  // short business key, e.g. "IT", "HR"

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 500)
    private String description;

    // Not @AllArgsConstructor: that would include id, which the database generates
    public Department(String code, String name, String description) {
        this.code = code;
        this.name = name;
        this.description = description;
    }
}
