package com.lsb.portal.notification.messaging;

import java.time.Instant;

// Copy of leave-service's event (each service owns its copy; no shared library). Arrives via RabbitMQ.
public record LeaveDecidedEvent(Long leaveId, Long employeeId, String employeeEmail,
                                String status, Long approverId, Instant decidedAt) {
}
