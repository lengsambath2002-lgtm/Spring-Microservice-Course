package com.lsb.portal.leave.messaging;

import java.time.Instant;

// Sent to RabbitMQ with routing key "leave.decided" (topic 14). Copied into notification-service.
public record LeaveDecidedEvent(Long leaveId, Long employeeId, String employeeEmail,
                                String status, Long approverId, Instant decidedAt) {
}
