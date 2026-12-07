package com.lsb.portal.leave.messaging;

import java.time.LocalDate;

// Sent to RabbitMQ with routing key "leave.requested" (topic 14). Copied into notification-service.
// managerId / managerEmail are null when employee-service was down (circuit breaker fallback).
public record LeaveRequestedEvent(Long leaveId, Long employeeId, String employeeName,
                                  Long managerId, String managerEmail,
                                  LocalDate startDate, LocalDate endDate, String type) {
}
