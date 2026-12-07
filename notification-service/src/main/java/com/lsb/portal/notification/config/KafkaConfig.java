package com.lsb.portal.notification.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

// Topic 15 (Kafka). The JSON deserializer is set in config-repo/notification-service.yml:
//   ErrorHandlingDeserializer → JacksonJsonDeserializer → AnnouncementPublishedEvent
// ErrorHandlingDeserializer matters: without it, ONE bad record (not JSON) would make the
// consumer fail on the same offset forever ("poison pill").
@Slf4j
@Configuration
public class KafkaConfig {

    // Boot plugs this bean into the listener container: retry a failed record twice (1s apart),
    // then log it and move on to the next offset.
    @Bean
    CommonErrorHandler kafkaErrorHandler() {
        return new DefaultErrorHandler(
                (record, ex) -> log.error("Skipping record {}-{}@{}: {}",
                        record.topic(), record.partition(), record.offset(), ex.toString()),
                new FixedBackOff(1000L, 2));
    }
}
