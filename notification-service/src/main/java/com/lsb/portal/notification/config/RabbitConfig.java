package com.lsb.portal.notification.config;

import com.lsb.portal.notification.messaging.LeaveDecidedEvent;
import com.lsb.portal.notification.messaging.LeaveRequestedEvent;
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

// Topic 14 (RabbitMQ). The consumer owns its queue. Spring creates all of this on startup:
//
//   portal.exchange (topic) ──"leave.*"──► notification.leave ──► LeaveEventListener
//                                                │ rejected after 3 tries
//                                                ▼
//                                 portal.dlx (direct) ──► notification.leave.dlq   (inspect in the UI :15672)
@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "portal.exchange";
    public static final String QUEUE = "notification.leave";
    public static final String DLX = "portal.dlx";
    public static final String DLQ = "notification.leave.dlq";

    @Bean
    TopicExchange portalExchange() {
        return new TopicExchange(EXCHANGE, true, false);       // same definition as in leave-service
    }

    @Bean
    Queue leaveQueue() {
        return QueueBuilder.durable(QUEUE)
                .deadLetterExchange(DLX)                        // failed messages go here...
                .deadLetterRoutingKey(DLQ)                      // ...with this routing key
                .build();
    }

    @Bean
    Binding leaveBinding() {
        // "leave.*" matches leave.requested and leave.decided
        return BindingBuilder.bind(leaveQueue()).to(portalExchange()).with("leave.*");
    }

    @Bean
    DirectExchange deadLetterExchange() {
        return new DirectExchange(DLX, true, false);
    }

    @Bean
    Queue deadLetterQueue() {
        return QueueBuilder.durable(DLQ).build();
    }

    @Bean
    Binding deadLetterBinding() {
        return BindingBuilder.bind(deadLetterQueue()).to(deadLetterExchange()).with(DLQ);
    }

    // JSON → OUR copies of the event records. leave-service sends the short type id in "__TypeId__".
    @Bean
    MessageConverter jsonMessageConverter() {
        DefaultJacksonJavaTypeMapper typeMapper = new DefaultJacksonJavaTypeMapper();
        typeMapper.setIdClassMapping(Map.of(
                "leaveRequested", LeaveRequestedEvent.class,
                "leaveDecided", LeaveDecidedEvent.class));
        JacksonJsonMessageConverter converter = new JacksonJsonMessageConverter();
        converter.setJavaTypeMapper(typeMapper);
        return converter;
    }
}
