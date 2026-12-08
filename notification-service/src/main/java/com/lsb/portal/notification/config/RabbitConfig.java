package com.lsb.portal.notification.config;

import com.lsb.portal.notification.messaging.ApprovalChangedEvent;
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

// Topic 14 (RabbitMQ). Every approval change of every request type:
//
//   portal.exchange ──"approval.*"──► notification.approvals ──► ApprovalEventListener
//                                           │ rejected after 3 tries
//                                           ▼
//                              portal.dlx ──► notification.approvals.dlq
@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "portal.exchange";
    public static final String QUEUE = "notification.approvals";
    public static final String DLX = "portal.dlx";
    public static final String DLQ = "notification.approvals.dlq";

    @Bean
    TopicExchange portalExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    Queue approvalsQueue() {
        return QueueBuilder.durable(QUEUE).deadLetterExchange(DLX).deadLetterRoutingKey(DLQ).build();
    }

    @Bean
    Binding approvalsBinding() {
        return BindingBuilder.bind(approvalsQueue()).to(portalExchange()).with("approval.*");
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

    @Bean
    MessageConverter jsonMessageConverter() {
        DefaultJacksonJavaTypeMapper typeMapper = new DefaultJacksonJavaTypeMapper();
        typeMapper.setIdClassMapping(Map.of("approvalChanged", ApprovalChangedEvent.class));
        JacksonJsonMessageConverter converter = new JacksonJsonMessageConverter();
        converter.setJavaTypeMapper(typeMapper);
        return converter;
    }
}
