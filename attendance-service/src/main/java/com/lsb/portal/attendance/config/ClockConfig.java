package com.lsb.portal.attendance.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

// "Today" comes from a Clock bean, so tests can fix the date instead of depending on when they run.
@Configuration
public class ClockConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();   // the company time zone comes from AttendancePolicy
    }
}
