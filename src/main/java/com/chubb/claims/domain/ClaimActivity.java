package com.chubb.claims.domain;

import java.time.Instant;
import java.util.UUID;

public record ClaimActivity(UUID id, UUID claimId, ClaimActivityType type, String actor,
                            String details, Instant createdAt) {
}
