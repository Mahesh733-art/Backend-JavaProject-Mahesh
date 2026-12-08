package com.chubb.claims.adapter.out.kafka;

import com.chubb.claims.adapter.out.persistence.OutboxEventEntity;
import com.chubb.claims.adapter.out.persistence.SpringDataOutboxRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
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
    private final int maximumAttempts;
    private final long publishTimeoutSeconds;

    public ClaimEventKafkaPublisher(SpringDataOutboxRepository events, KafkaTemplate<String, String> kafka,
                                    @Value("${claims.kafka.topic}") String topic,
                                    @Value("${claims.kafka.max-attempts:10}") int maximumAttempts,
                                    @Value("${claims.kafka.publish-timeout-seconds:10}") long publishTimeoutSeconds) {
        if (maximumAttempts < 1 || publishTimeoutSeconds < 1) {
            throw new IllegalArgumentException("Kafka retry limit and publish timeout must be positive");
        }
        this.events = events;
        this.kafka = kafka;
        this.topic = topic;
        this.maximumAttempts = maximumAttempts;
        this.publishTimeoutSeconds = publishTimeoutSeconds;
    }

    @Scheduled(fixedDelayString = "${claims.kafka.poll-interval-ms:5000}")
    @Transactional
    public void publishPending() {
        List<OutboxEventEntity> batch = events
                .findTop100ByPublishedAtIsNullAndDeadLetteredAtIsNullOrderByCreatedAtAsc();
        List<PendingSend> sends = new ArrayList<>(batch.size());

        for (OutboxEventEntity event : batch) {
            try {
                CompletableFuture<SendResult<String, String>> future =
                        kafka.send(topic, event.getClaimId().toString(), event.getPayload());
                sends.add(new PendingSend(event, future));
            } catch (RuntimeException exception) {
                markFailed(event, exception.getMessage());
            }
        }

        if (!sends.isEmpty()) {
            try {
                CompletableFuture.allOf(sends.stream().map(PendingSend::future)
                                .toArray(CompletableFuture[]::new))
                        .get(publishTimeoutSeconds, TimeUnit.SECONDS);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                return;
            } catch (ExecutionException | TimeoutException ignored) {
                // Inspect each result below so successful sends are acknowledged independently.
            }
        }

        for (PendingSend send : sends) {
            if (send.future().isDone() && !send.future().isCompletedExceptionally()
                    && !send.future().isCancelled()) {
                send.future().join();
                send.event().markPublished(Instant.now());
            } else {
                markFailed(send.event(), failureMessage(send.future()));
            }
        }
        events.saveAll(batch);
    }

    private void markFailed(OutboxEventEntity event, String message) {
        event.markFailed(message, Instant.now(), maximumAttempts);
        log.warn("Claim event {} publish failed (attempt {}/{})",
                event.getId(), event.getAttempts(), maximumAttempts);
    }

    private String failureMessage(CompletableFuture<SendResult<String, String>> future) {
        if (!future.isDone()) {
            return "Kafka acknowledgement timed out after " + publishTimeoutSeconds + " seconds";
        }
        try {
            future.join();
            return "Kafka send was cancelled";
        } catch (CompletionException exception) {
            Throwable cause = exception.getCause();
            return cause == null ? exception.getMessage() : cause.getMessage();
        }
    }

    private record PendingSend(OutboxEventEntity event, CompletableFuture<SendResult<String, String>> future) {
    }
}
