package com.lsb.portal.leave.messaging;

import com.lsb.portal.leave.config.RabbitConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

// Topic 14 (RabbitMQ): fire-and-forget. leave-service does not wait for notification-service.
//
// The message is sent AFTER the database transaction commits. If we sent it before and the
// transaction then rolled back, notification-service would announce a leave that doesn't exist.
// (A full solution is the Transactional Outbox pattern — a stretch goal.)
@Slf4j
@Component
@RequiredArgsConstructor
public class LeaveEventPublisher {

    private final RabbitTemplate rabbit;

    public void leaveRequested(LeaveRequestedEvent event) {
        afterCommit(RabbitConfig.LEAVE_REQUESTED, event);
    }

    public void leaveDecided(LeaveDecidedEvent event) {
        afterCommit(RabbitConfig.LEAVE_DECIDED, event);
    }

    private void afterCommit(String routingKey, Object event) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    send(routingKey, event);
                }
            });
        } else {
            send(routingKey, event);
        }
    }

    private void send(String routingKey, Object event) {
        try {
            rabbit.convertAndSend(RabbitConfig.EXCHANGE, routingKey, event);
            log.info("Published {} {}", routingKey, event);
        } catch (RuntimeException ex) {
            // The leave is already saved; a lost notification must not turn the answer into a 500.
            log.error("Could not publish {} (RabbitMQ down?): {}", routingKey, ex.toString());
        }
    }
}
