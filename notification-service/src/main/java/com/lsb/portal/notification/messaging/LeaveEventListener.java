package com.lsb.portal.notification.messaging;

import com.lsb.portal.notification.config.RabbitConfig;
import com.lsb.portal.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitHandler;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

// Topic 14: one queue, two kinds of message. @RabbitHandler picks the method by the payload type
// (the JSON converter turns the "__TypeId__" header into LeaveRequestedEvent or LeaveDecidedEvent).
//
// If a handler throws, Spring retries 3 times (config-repo/notification-service.yml), then the
// message is rejected and RabbitMQ moves it to the dead-letter queue "notification.leave.dlq".
@Component
@RequiredArgsConstructor
@RabbitListener(queues = RabbitConfig.QUEUE)
public class LeaveEventListener {

    private final NotificationService notifications;

    @RabbitHandler
    public void onLeaveRequested(LeaveRequestedEvent e) {
        notifications.notify(e.managerEmail(), "%s requested %s leave %s → %s (request #%d)"
                .formatted(e.employeeName(), e.type(), e.startDate(), e.endDate(), e.leaveId()));
    }

    @RabbitHandler
    public void onLeaveDecided(LeaveDecidedEvent e) {
        notifications.notify(e.employeeEmail(), "Your leave request #%d was %s"
                .formatted(e.leaveId(), e.status()));
    }
}
