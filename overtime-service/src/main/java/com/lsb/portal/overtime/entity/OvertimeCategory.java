package com.lsb.portal.overtime.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// A group of employees with the same overtime limits (bizweb JobType SW / NON_SW, whose numbers were
// hard-coded: 40 h or 12 h a month, 3 h on a weekday, 6 h or 5 h on a weekend / holiday).
@Entity
@Table(name = "overtime_category")
@Getter
@Setter
@NoArgsConstructor
public class OvertimeCategory {

    @Id
    @Column(length = 40)
    private String code;

    @Column(nullable = false)
    private String name;

    private double monthlyLimitHours;

    private double maxWeekdayHours;

    // A weekday request longer than this needs a written justification (bizweb: 2 h, reason starting "**").
    // null = never needed.
    private Double justificationAfterWeekdayHours;

    private double maxWeekendHours;
    private double maxHolidayHours;

    private boolean active = true;

    public OvertimeCategory(String code, String name, double monthlyLimitHours, double maxWeekdayHours,
                            Double justificationAfterWeekdayHours, double maxWeekendHours, double maxHolidayHours) {
        this.code = code;
        this.name = name;
        this.monthlyLimitHours = monthlyLimitHours;
        this.maxWeekdayHours = maxWeekdayHours;
        this.justificationAfterWeekdayHours = justificationAfterWeekdayHours;
        this.maxWeekendHours = maxWeekendHours;
        this.maxHolidayHours = maxHolidayHours;
    }

    public double maxHours(DayType type) {
        return switch (type) {
            case WEEKDAY -> maxWeekdayHours;
            case WEEKEND -> maxWeekendHours;
            case HOLIDAY -> maxHolidayHours;
        };
    }
}
