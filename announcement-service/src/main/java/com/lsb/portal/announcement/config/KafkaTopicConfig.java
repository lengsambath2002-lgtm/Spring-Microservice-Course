package com.lsb.portal.announcement.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

// Topic 15: Spring's KafkaAdmin creates this topic on startup if it does not exist.
// 3 partitions → up to 3 instances of one consumer group can read in parallel.
// 1 replica    → we only run one Kafka broker in Docker Compose.
@Configuration
public class KafkaTopicConfig {

    @Bean
    NewTopic announcementsTopic(@Value("${portal.announcements.topic:company.announcements}") String name) {
        return TopicBuilder.name(name).partitions(3).replicas(1).build();
    }
}
