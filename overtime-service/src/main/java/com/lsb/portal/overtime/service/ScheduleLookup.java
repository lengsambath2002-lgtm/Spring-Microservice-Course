package com.lsb.portal.overtime.service;

import com.lsb.portal.overtime.client.AttendanceClient;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalTime;

// When the caller's working day ends (their schedule in attendance-service)
@Service
@RequiredArgsConstructor
public class ScheduleLookup {

    private static final String ATTENDANCE_SERVICE = "attendance-service";

    private final AttendanceClient client;

    @Retry(name = ATTENDANCE_SERVICE, fallbackMethod = "endFallback")
    @CircuitBreaker(name = ATTENDANCE_SERVICE)
    public LocalTime myWorkEnd() {
        return client.mySettings().effectiveSchedule().endTime();
    }

    private LocalTime endFallback(Throwable ex) {
        throw RemoteFailures.unavailable(ATTENDANCE_SERVICE, ex);
    }
}
