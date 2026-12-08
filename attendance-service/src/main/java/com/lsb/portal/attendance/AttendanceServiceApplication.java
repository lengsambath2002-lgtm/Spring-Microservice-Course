package com.lsb.portal.attendance;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

// Attendance (ported from bizweb): employees check in/out from a registered device inside an office
// geofence; late / early / missing scans are worked out per day from HR-editable rules, the
// employee's work schedule, and the leave + holiday data of leave-service.
@SpringBootApplication
@EnableFeignClients
public class AttendanceServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AttendanceServiceApplication.class, args);
    }
}
