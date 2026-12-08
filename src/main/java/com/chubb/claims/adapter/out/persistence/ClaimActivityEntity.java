package com.chubb.claims.adapter.out.persistence;

import com.chubb.claims.domain.ClaimActivity;
import com.chubb.claims.domain.ClaimActivityType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "claim_activities")
public class ClaimActivityEntity {
    @Id
    private UUID id;
    @Column(name = "claim_id", nullable = false)
    private UUID claimId;
    @Enumerated(EnumType.STRING)
    @Column(name = "activity_type", nullable = false, length = 30)
    private ClaimActivityType type;
    @Column(nullable = false, length = 120)
    private String actor;
    @Column(nullable = false, length = 2000)
    private String details;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected ClaimActivityEntity() {
    }

    static ClaimActivityEntity from(ClaimActivity activity) {
        ClaimActivityEntity entity = new ClaimActivityEntity();
        entity.id = activity.id();
        entity.claimId = activity.claimId();
        entity.type = activity.type();
        entity.actor = activity.actor();
        entity.details = activity.details();
        entity.createdAt = activity.createdAt();
        return entity;
    }

    ClaimActivity toDomain() {
        return new ClaimActivity(id, claimId, type, actor, details, createdAt);
    }
}
