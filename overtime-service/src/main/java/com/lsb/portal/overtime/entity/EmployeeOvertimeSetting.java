package com.lsb.portal.overtime.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// The category HR put an employee in (no row = the policy's default category)
@Entity
@Table(name = "employee_overtime_setting")
@Getter
@Setter
@NoArgsConstructor
public class EmployeeOvertimeSetting {

    @Id
    private Long employeeId;

    @Column(nullable = false)
    private String categoryCode;

    public EmployeeOvertimeSetting(Long employeeId, String categoryCode) {
        this.employeeId = employeeId;
        this.categoryCode = categoryCode;
    }
}
