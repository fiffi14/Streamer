/* Copyright 2026 UnitedCloud. All rights reserved. */
package uc.streamer.kafka;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopicConfig {

  @Value("${kafka.topic.capacity-reporting:streamer-capacity-topic}")
  private String topicName;

  @Bean
  public NewTopic capacityReportingTopic() {
    return TopicBuilder.name(topicName)
        .partitions(1) // more partitions is usable for more consumers
        .replicas(1) // 1 replica is sufficient for local development loops
        .build();
  }
}
