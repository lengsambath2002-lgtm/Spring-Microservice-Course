package com.lsb.portal.overtime.config;

import com.lsb.portal.overtime.messaging.ApprovalChangedEvent;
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

//   approval-service ──► portal.exchange ──"approval.overtime"──► overtime.approvals ──► ApprovalEventListener
//                                                                     │ rejected after 3 tries
//                                                                     ▼
//                                                  portal.dlx ──► overtime.approvals.dlq
@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "portal.exchange";
    public static final String APPROVAL_QUEUE = "overtime.approvals";
    public static final String APPROVAL_KEY = "approval.overtime";
    public static final String DLX = "portal.dlx";
    public static final String APPROVAL_DLQ = "overtime.approvals.dlq";

    @Bean
    TopicExchange portalExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    Queue approvalQueue() {
        return QueueBuilder.durable(APPROVAL_QUEUE).deadLetterExchange(DLX).deadLetterRoutingKey(APPROVAL_DLQ).build();
    }

    @Bean
    Binding approvalBinding() {
        return BindingBuilder.bind(approvalQueue()).to(portalExchange()).with(APPROVAL_KEY);
    }

    @Bean
    DirectExchange deadLetterExchange() {
        return new DirectExchange(DLX, true, false);
    }

    @Bean
    Queue approvalDeadLetterQueue() {
        return QueueBuilder.durable(APPROVAL_DLQ).build();
    }

    @Bean
    Binding approvalDeadLetterBinding() {
        return BindingBuilder.bind(approvalDeadLetterQueue()).to(deadLetterExchange()).with(APPROVAL_DLQ);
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
