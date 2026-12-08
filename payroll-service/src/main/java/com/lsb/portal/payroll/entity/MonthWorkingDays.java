package com.lsb.portal.payroll.entity;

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

// Working days of one month, set by HR (bizweb MonthWorkingDays). Missing month = policy.defaultWorkingDays.
@Entity
@Table(name = "month_working_days", uniqueConstraints = @UniqueConstraint(columnNames = {"pay_year", "pay_month"}))
@Getter
@Setter
@NoArgsConstructor
public class MonthWorkingDays {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "pay_year", nullable = false)
    private int year;

    @Column(name = "pay_month", nullable = false)
    private int month;

    @Column(nullable = false)
    private int workingDays;

    public MonthWorkingDays(int year, int month, int workingDays) {
        this.year = year;
        this.month = month;
        this.workingDays = workingDays;
    }
}
