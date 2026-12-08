package com.lsb.portal.overtime.messaging;

import com.lsb.portal.overtime.config.RabbitConfig;
import com.lsb.portal.overtime.service.ApprovalSync;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

// Every change of an overtime's approval (decided from /api/approvals/inbox, by HR...) is copied here.
// Idempotent: the answer of our own call may already have copied the same change.
@Slf4j
@Component
@RequiredArgsConstructor
public class ApprovalEventListener {

    private final ApprovalSync sync;

    @RabbitListener(queues = RabbitConfig.APPROVAL_QUEUE)
    public void onApprovalChanged(ApprovalChangedEvent event) {
        if (event.approval() == null || !"OVERTIME".equalsIgnoreCase(event.approval().requestType())) {
            return;
        }
        log.info("Approval {} of overtime {}: {}", event.approval().id(), event.approval().referenceId(), event.action());
        sync.apply(event.approval().referenceId(), event.approval());
    }
}
