package com.lsb.portal.leave.messaging;

import com.lsb.portal.leave.config.RabbitConfig;
import com.lsb.portal.leave.service.ApprovalSync;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

// approval-service publishes every change of a leave's approval (another manager approved, HR decided...).
// We copy it onto the leave request. The same change may also come back from our own call: applying is
// idempotent, so whichever arrives second does nothing.
@Slf4j
@Component
@RequiredArgsConstructor
public class ApprovalEventListener {

    private final ApprovalSync sync;

    @RabbitListener(queues = RabbitConfig.APPROVAL_QUEUE)
    public void onApprovalChanged(ApprovalChangedEvent event) {
        if (event.approval() == null || !"LEAVE".equalsIgnoreCase(event.approval().requestType())) {
            return;
        }
        log.info("Approval {} of leave {}: {}", event.approval().id(), event.approval().referenceId(), event.action());
        sync.apply(event.approval().referenceId(), event.approval());
    }
}
