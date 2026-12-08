package com.chubb.claims.adapter.out.persistence;

import com.chubb.claims.adapter.out.kafka.ClaimEventKafkaPublisher;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ClaimEventKafkaPublisherTest {
    @Test
    void dispatchesBatchBeforeWaitingForAcknowledgements() throws Exception {
        var first = event();
        var second = event();
        var repository = mock(SpringDataOutboxRepository.class);
        var kafka = mock(KafkaTemplate.class);
        var futures = new CopyOnWriteArrayList<CompletableFuture<SendResult<String, String>>>();
        var bothSendsStarted = new CountDownLatch(2);
        when(repository.findTop100ByPublishedAtIsNullAndDeadLetteredAtIsNullOrderByCreatedAtAsc())
                .thenReturn(List.of(first, second));
        when(kafka.send(eq("claims.lifecycle.v1"), anyString(), anyString())).thenAnswer(invocation -> {
            var future = new CompletableFuture<SendResult<String, String>>();
            futures.add(future);
            bothSendsStarted.countDown();
            return future;
        });
        var publisher = new ClaimEventKafkaPublisher(repository, kafka, "claims.lifecycle.v1", 3, 5);
        var executor = Executors.newSingleThreadExecutor();
        try {
            var publishing = executor.submit(publisher::publishPending);
            assertTrue(bothSendsStarted.await(2, TimeUnit.SECONDS),
                    "Every record should be sent before the publisher waits for acknowledgements");
            futures.forEach(future -> future.complete(null));
            publishing.get(2, TimeUnit.SECONDS);
        } finally {
            executor.shutdownNow();
        }

        assertNotNull(first.getPublishedAt());
        assertNotNull(second.getPublishedAt());
        assertNull(first.getDeadLetteredAt());
        assertNull(second.getDeadLetteredAt());
    }

    @Test
    void deadLettersAnEventAfterItsConfiguredRetryLimit() {
        var failed = event();
        var repository = mock(SpringDataOutboxRepository.class);
        var kafka = mock(KafkaTemplate.class);
        when(repository.findTop100ByPublishedAtIsNullAndDeadLetteredAtIsNullOrderByCreatedAtAsc())
                .thenReturn(List.of(failed));
        when(kafka.send(eq("claims.lifecycle.v1"), anyString(), anyString()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("broker unavailable")));
        var publisher = new ClaimEventKafkaPublisher(repository, kafka, "claims.lifecycle.v1", 1, 1);

        publisher.publishPending();

        assertTrue(failed.getAttempts() == 1);
        assertNotNull(failed.getDeadLetteredAt());
        assertNull(failed.getPublishedAt());
    }

    private OutboxEventEntity event() {
        Instant now = Instant.now();
        return OutboxEventEntity.create(UUID.randomUUID(), UUID.randomUUID(), "{}", now);
    }
}
