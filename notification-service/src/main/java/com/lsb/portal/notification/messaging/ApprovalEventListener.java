package com.lsb.portal.notification.messaging;

import com.lsb.portal.notification.config.RabbitConfig;
import com.lsb.portal.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

// Every approval change → who must hear about it (NotificationService.onApproval decides).
// A failing message is retried 3 times, then goes to notification.approvals.dlq.
@Component
@RequiredArgsConstructor
public class ApprovalEventListener {

    private final NotificationService notifications;

    @RabbitListener(queues = RabbitConfig.QUEUE)
    public void onApprovalChanged(ApprovalChangedEvent event) {
        notifications.onApproval(event);
    }
}
