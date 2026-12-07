package com.lsb.portal.notification.messaging;

import java.time.LocalDate;

// Copy of leave-service's event (each service owns its copy; no shared library). Arrives via RabbitMQ.
// managerId / managerEmail are null when employee-service was down (circuit breaker fallback).
public record LeaveRequestedEvent(Long leaveId, Long employeeId, String employeeName,
                                  Long managerId, String managerEmail,
                                  LocalDate startDate, LocalDate endDate, String type) {
}
