package com.lsb.portal.leave.config;

import com.lsb.portal.leave.messaging.ApprovalChangedEvent;
import com.lsb.portal.leave.messaging.LeaveDecidedEvent;
import com.lsb.portal.leave.messaging.LeaveRequestedEvent;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.DefaultJacksonJavaTypeMapper;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Map;

// Topic 14 (RabbitMQ):
//
//   leave-service ──► portal.exchange (topic) ──"leave.requested"──► notification.leave ──► notification-service
//                                             ──"leave.decided"───►    (binding "leave.*")
//
//   approval-service ──► portal.exchange ──"approval.leave"──► leave.approvals ──► ApprovalEventListener
//                                                                   │ rejected after 3 tries → portal.dlx → leave.approvals.dlq
//
// The PRODUCER only knows the exchange and the routing key. The queue, its binding and the
// dead-letter queue belong to the CONSUMER (notification-service/RabbitConfig).
@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "portal.exchange";
    public static final String LEAVE_REQUESTED = "leave.requested";
    public static final String LEAVE_DECIDED = "leave.decided";

    // Consumer side: approval-service publishes "approval.leave" on every change of a leave's approval
    public static final String APPROVAL_QUEUE = "leave.approvals";
    public static final String APPROVAL_KEY = "approval.leave";
    public static final String DLX = "portal.dlx";
    public static final String APPROVAL_DLQ = "leave.approvals.dlq";

    @Bean
    TopicExchange portalExchange() {
        return new TopicExchange(EXCHANGE, true, false);    // durable: survives a broker restart
    }

    @Bean
    Queue approvalQueue() {
        return QueueBuilder.durable(APPROVAL_QUEUE)
                .deadLetterExchange(DLX)                 // still failing after the retries → the DLQ
                .deadLetterRoutingKey(APPROVAL_DLQ)
                .build();
    }

    @Bean
    Binding approvalBinding() {
        return BindingBuilder.bind(approvalQueue()).to(portalExchange()).with(APPROVAL_KEY);
    }

    @Bean
    DirectExchange deadLetterExchange() {
        return new DirectExchange(DLX, true, false);     // same definition as in notification-service
    }

    @Bean
    Queue approvalDeadLetterQueue() {
        return QueueBuilder.durable(APPROVAL_DLQ).build();
    }

    @Bean
    Binding approvalDeadLetterBinding() {
        return BindingBuilder.bind(approvalDeadLetterQueue()).to(deadLetterExchange()).with(APPROVAL_DLQ);
    }

    // Send events as JSON instead of Java serialization.
    // The "__TypeId__" header carries a short name ("leaveRequested"), not our class name,
    // so the consumer can map it to ITS OWN copy of the record (different package).
    @Bean
    MessageConverter jsonMessageConverter() {
        DefaultJacksonJavaTypeMapper typeMapper = new DefaultJacksonJavaTypeMapper();
        typeMapper.setIdClassMapping(Map.of(
                "leaveRequested", LeaveRequestedEvent.class,
                "leaveDecided", LeaveDecidedEvent.class,
                "approvalChanged", ApprovalChangedEvent.class));
        JacksonJsonMessageConverter converter = new JacksonJsonMessageConverter();
        converter.setJavaTypeMapper(typeMapper);
        return converter;
    }
}
