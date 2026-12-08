package com.lsb.portal.approval.messaging;

import com.lsb.portal.approval.config.RabbitConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

// Sent AFTER the commit, so nobody hears about a change that was rolled back
@Slf4j
@Component
@RequiredArgsConstructor
public class ApprovalEventPublisher {

    private final RabbitTemplate rabbit;

    public void changed(ApprovalChangedEvent event) {
        String key = RabbitConfig.routingKey(event.approval().requestType());
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    send(key, event);
                }
            });
        } else {
            send(key, event);
        }
    }

    private void send(String key, ApprovalChangedEvent event) {
        try {
            rabbit.convertAndSend(RabbitConfig.EXCHANGE, key, event);
            log.info("Published {} approval {} {}", key, event.approval().id(), event.action());
        } catch (RuntimeException ex) {
            log.error("Could not publish {} (RabbitMQ down?): {}", key, ex.toString());
        }
    }
}
