package fr.cytech.philosophes.philosopher;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaConfig {

    public static final String TOPIC = "philo-events";

    @Bean
    public NewTopic philoEvents() {
        return TopicBuilder.name(TOPIC).partitions(3).replicas(1).build();
    }
}