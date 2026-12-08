package com.lsb.portal.overtime;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

// Overtime (ported from bizweb): requests checked against HR-editable limits, approved level by level.
@SpringBootApplication
@EnableFeignClients
public class OvertimeServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(OvertimeServiceApplication.class, args);
    }
}
