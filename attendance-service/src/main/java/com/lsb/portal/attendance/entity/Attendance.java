package com.lsb.portal.attendance.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

// One employee's scans on one day (bizweb Attendance). Statuses (late, early...) are NOT stored:
// they are worked out when read, so a change to the policy, a leave or an exception applies at once.
// The schedule times are copied in at the first scan, so a later schedule change does not rewrite history.
@Entity
@Table(name = "attendance", uniqueConstraints = @UniqueConstraint(columnNames = {"employee_id", "work_date"}))
@Getter
@Setter
@NoArgsConstructor
public class Attendance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    private String employeeName;

    @Column(name = "work_date", nullable = false)
    private LocalDate date;

    private Long scheduleId;
    private LocalTime startTime;
    private LocalTime endTime;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "attendance_scan", joinColumns = @JoinColumn(name = "attendance_id"))
    @OrderColumn(name = "scan_order")
    private List<Scan> scans = new ArrayList<>();

    private String note;

    public Attendance(Long employeeId, String employeeName, LocalDate date, WorkSchedule schedule) {
        this.employeeId = employeeId;
        this.employeeName = employeeName;
        this.date = date;
        this.scheduleId = schedule.getId();
        this.startTime = schedule.getStartTime();
        this.endTime = schedule.getEndTime();
    }
}
