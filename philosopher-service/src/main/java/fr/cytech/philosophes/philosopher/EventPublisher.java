package fr.cytech.philosophes.philosopher;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class EventPublisher {

    private static final Logger log = LoggerFactory.getLogger(EventPublisher.class);
    private final KafkaTemplate<String, PhilosopherEvent> kafka;

    public EventPublisher(KafkaTemplate<String, PhilosopherEvent> kafka) {
        this.kafka = kafka;
    }

    public void publish(PhilosopherEvent event) {
        // Clé = id du philosophe -> tous ses événements vont dans la MÊME partition
        // -> Kafka garantit qu'ils sont lus dans l'ordre d'envoi
        kafka.send(KafkaConfig.TOPIC, String.valueOf(event.philosopherId()), event);
        log.info("[P{}] {} (horloge={})", event.philosopherId(), event.type(), event.logicalClock());
    }
}