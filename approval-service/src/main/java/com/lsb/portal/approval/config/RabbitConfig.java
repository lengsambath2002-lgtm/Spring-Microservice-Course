package com.lsb.portal.approval.config;

import com.lsb.portal.approval.messaging.ApprovalChangedEvent;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.DefaultJacksonJavaTypeMapper;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Locale;
import java.util.Map;

//   approval-service ──► portal.exchange ──"approval.leave"────► leave-service    (queue leave.approvals)
//                                         ──"approval.overtime"─► overtime-service (queue overtime.approvals)
// Each owning service declares its own queue (the consumer owns the queue).
@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "portal.exchange";

    public static String routingKey(String requestType) {
        return "approval." + requestType.toLowerCase(Locale.ROOT);
    }

    @Bean
    TopicExchange portalExchange() {
        return new TopicExchange(EXCHANGE, true, false);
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
