package com.lsb.portal.payroll.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

// The overtime-pay rules (one row). Defaults = the numbers hardcoded in bizweb SalaryImportService;
// HR changes them with PUT /api/payroll/policy.
//   hourly rate = salary / working days of the month / hoursPerDay
//   fee         = hourly rate x paid hours x multiplier (weekday / weekend / holiday)
//   paid hours  = actual hours, but on a weekday at most weekdayPaidHoursCap
//                 (justifiedWeekdayPaidHoursCap when the request has a justification; bizweb: reason "**")
//   meal        = weekday: weekdayMealFee from weekdayMealMinHours;
//                 weekend / holiday: weekendMealFee from weekendMealMinHours
//                 (specialHolidayMealFee on holidays whose name contains a specialHolidayKeyword)
@Entity
@Table(name = "payroll_policy")
@Getter
@Setter
@NoArgsConstructor
public class PayrollPolicy {

    public static final long ID = 1L;

    @Id
    private Long id = ID;

    @Column(length = 3, nullable = false)
    private String currency = "USD";

    private int defaultWorkingDays = 22;           // when HR didn't set the month (bizweb DEFAULT_WORKING_DAYS)

    @Column(columnDefinition = "integer default 62")
    private int maxPeriodDays = 62;                // longest overtime period of one calculation

    @Column(precision = 6, scale = 2)
    private BigDecimal hoursPerDay = new BigDecimal("8");

    @Column(precision = 6, scale = 2)
    private BigDecimal weekdayMultiplier = new BigDecimal("1.5");

    @Column(precision = 6, scale = 2)
    private BigDecimal weekendMultiplier = new BigDecimal("2.0");

    @Column(precision = 6, scale = 2)
    private BigDecimal holidayMultiplier = new BigDecimal("2.0");

    @Column(precision = 6, scale = 2)
    private BigDecimal weekdayPaidHoursCap = new BigDecimal("2");

    @Column(precision = 6, scale = 2)
    private BigDecimal justifiedWeekdayPaidHoursCap = new BigDecimal("3");

    @Column(precision = 10, scale = 2)
    private BigDecimal weekdayMealFee = new BigDecimal("2.00");

    @Column(precision = 6, scale = 2)
    private BigDecimal weekdayMealMinHours = new BigDecimal("1");

    @Column(precision = 10, scale = 2)
    private BigDecimal weekendMealFee = new BigDecimal("2.00");

    @Column(precision = 6, scale = 2)
    private BigDecimal weekendMealMinHours = new BigDecimal("5");

    @Column(precision = 10, scale = 2)
    private BigDecimal specialHolidayMealFee = new BigDecimal("5.00");

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "payroll_policy_special_holiday", joinColumns = @JoinColumn(name = "policy_id"))
    @Column(name = "keyword", length = 100)
    private List<String> specialHolidayKeywords = new ArrayList<>(List.of("khmer new year", "pchum ben", "water festival"));
}
