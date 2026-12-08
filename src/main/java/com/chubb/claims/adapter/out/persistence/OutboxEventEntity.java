package com.chubb.claims.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "claim_event_outbox")
public class OutboxEventEntity {
    @Id
    private UUID id;
    @Column(name = "claim_id", nullable = false)
    private UUID claimId;
    @Column(nullable = false, columnDefinition = "text")
    private String payload;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "published_at")
    private Instant publishedAt;
    @Column(name = "dead_lettered_at")
    private Instant deadLetteredAt;
    @Column(nullable = false)
    private int attempts;
    @Column(name = "last_error", length = 1000)
    private String lastError;

    protected OutboxEventEntity() {
    }

    static OutboxEventEntity create(UUID id, UUID claimId, String payload, Instant createdAt) {
        OutboxEventEntity entity = new OutboxEventEntity();
        entity.id = id;
        entity.claimId = claimId;
        entity.payload = payload;
        entity.createdAt = createdAt;
        entity.attempts = 0;
        return entity;
    }

    public UUID getId() { return id; }
    public UUID getClaimId() { return claimId; }
    public String getPayload() { return payload; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getPublishedAt() { return publishedAt; }
    public Instant getDeadLetteredAt() { return deadLetteredAt; }
    public int getAttempts() { return attempts; }
    public void markPublished(Instant at) { publishedAt = at; }
    public void markFailed(String error, Instant at, int maximumAttempts) {
        attempts++;
        lastError = error == null ? "Unknown Kafka publishing failure" : error.substring(0, Math.min(error.length(), 1000));
        if (attempts >= maximumAttempts) {
            deadLetteredAt = at;
        }
    }
}
