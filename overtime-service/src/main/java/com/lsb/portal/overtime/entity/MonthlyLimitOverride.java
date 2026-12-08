package com.lsb.portal.overtime.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// HR gives one employee a different limit for one month (bizweb OvertimeBalance.monthlyLimitHours)
@Entity
@Table(name = "monthly_limit_override",
        uniqueConstraints = @UniqueConstraint(columnNames = {"employee_id", "limit_year", "limit_month"}))
@Getter
@Setter
@NoArgsConstructor
public class MonthlyLimitOverride {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "limit_year", nullable = false)
    private int year;

    @Column(name = "limit_month", nullable = false)
    private int month;

    private double limitHours;

    private String setBy;

    public MonthlyLimitOverride(Long employeeId, int year, int month) {
        this.employeeId = employeeId;
        this.year = year;
        this.month = month;
    }
}
