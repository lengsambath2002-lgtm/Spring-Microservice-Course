package com.lsb.portal.attendance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalTime;

// Working hours, e.g. "Office hours 08:00-17:00" (bizweb HourSet + WorkHourSet).
// HR creates as many as needed; one per work type is the default for people without an assignment.
@Entity
@Table(name = "work_schedule")
@Getter
@Setter
@NoArgsConstructor
public class WorkSchedule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    @Column(nullable = false)
    private String workType;              // FULL_TIME or PART_TIME (same values as employee-service)

    @Column(nullable = false)
    private LocalTime startTime;

    @Column(nullable = false)
    private LocalTime endTime;

    private boolean defaultForWorkType;

    private boolean active = true;

    public WorkSchedule(String name, String workType, LocalTime startTime, LocalTime endTime, boolean defaultForWorkType) {
        this.name = name;
        this.workType = workType;
        this.startTime = startTime;
        this.endTime = endTime;
        this.defaultForWorkType = defaultForWorkType;
    }
}
