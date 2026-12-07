package com.lsb.portal.leave.config;

import com.lsb.portal.leave.messaging.LeaveDecidedEvent;
import com.lsb.portal.leave.messaging.LeaveRequestedEvent;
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
// The PRODUCER only knows the exchange and the routing key. The queue, its binding and the
// dead-letter queue belong to the CONSUMER (notification-service/RabbitConfig).
@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "portal.exchange";
    public static final String LEAVE_REQUESTED = "leave.requested";
    public static final String LEAVE_DECIDED = "leave.decided";

    @Bean
    TopicExchange portalExchange() {
        return new TopicExchange(EXCHANGE, true, false);    // durable: survives a broker restart
    }

    // Send events as JSON instead of Java serialization.
    // The "__TypeId__" header carries a short name ("leaveRequested"), not our class name,
    // so the consumer can map it to ITS OWN copy of the record (different package).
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
