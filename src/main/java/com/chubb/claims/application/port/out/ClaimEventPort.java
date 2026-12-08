package com.chubb.claims.application.port.out;

import com.chubb.claims.domain.Claim;
import com.chubb.claims.domain.ClaimActivityType;

import java.time.Instant;
import java.util.UUID;

public interface ClaimEventPort {
    void record(ClaimLifecycleEvent event);

    record ClaimLifecycleEvent(UUID eventId, UUID claimId, String claimNumber, String market,
                               String claimType, String activityType, String status, Instant occurredAt) {
        public static ClaimLifecycleEvent from(Claim claim, ClaimActivityType type, Instant at) {
            return new ClaimLifecycleEvent(UUID.randomUUID(), claim.getId(), claim.getClaimNumber(),
                    claim.getMarket().name(), claim.getType().name(), type.name(), claim.getStatus().name(), at);
        }
    }
}
