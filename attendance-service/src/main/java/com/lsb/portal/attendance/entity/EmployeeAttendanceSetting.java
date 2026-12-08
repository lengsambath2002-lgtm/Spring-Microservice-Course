package com.lsb.portal.attendance.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// What HR set for one employee. Empty fields fall back to the defaults:
//   scheduleId null           -> the default schedule of the employee's work type
//   allowMultipleDevices null -> AttendancePolicy.allowMultipleDevices
//   exemptFromLocation        -> may scan from anywhere (e.g. field staff)
@Entity
@Table(name = "employee_attendance_setting")
@Getter
@Setter
@NoArgsConstructor
public class EmployeeAttendanceSetting {

    @Id
    private Long employeeId;

    private Long scheduleId;

    private Boolean allowMultipleDevices;

    private boolean exemptFromLocation;

    public EmployeeAttendanceSetting(Long employeeId) {
        this.employeeId = employeeId;
    }
}
