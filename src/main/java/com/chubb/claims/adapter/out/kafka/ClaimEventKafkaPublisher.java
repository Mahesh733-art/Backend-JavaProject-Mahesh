package com.chubb.claims.adapter.out.kafka;

import com.chubb.claims.adapter.out.persistence.OutboxEventEntity;
import com.chubb.claims.adapter.out.persistence.SpringDataOutboxRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Component
@ConditionalOnProperty(name = "claims.kafka.enabled", havingValue = "true")
public class ClaimEventKafkaPublisher {
    private static final Logger log = LoggerFactory.getLogger(ClaimEventKafkaPublisher.class);
    private final SpringDataOutboxRepository events;
    private final KafkaTemplate<String, String> kafka;
    private final String topic;

    public ClaimEventKafkaPublisher(SpringDataOutboxRepository events, KafkaTemplate<String, String> kafka,
                                    @Value("${claims.kafka.topic}") String topic) {
        this.events = events;
        this.kafka = kafka;
        this.topic = topic;
    }

    @Scheduled(fixedDelayString = "${claims.kafka.poll-interval-ms:5000}")
    @Transactional
    public void publishPending() {
        for (OutboxEventEntity event : events.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc()) {
            try {
                kafka.send(topic, event.getClaimId().toString(), event.getPayload()).get(10, TimeUnit.SECONDS);
                event.markPublished(Instant.now());
                events.save(event);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                return;
            } catch (ExecutionException | TimeoutException exception) {
                event.markFailed(exception.getMessage());
                events.save(event);
                log.warn("Could not publish claim event {} (attempt {})", event.getId(), event.getAttempts(), exception);
            }
        }
    }
}
