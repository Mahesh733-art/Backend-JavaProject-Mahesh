package com.chubb.claims.adapter.in.web;

import com.chubb.claims.domain.ClaimActivity;
import com.chubb.claims.domain.ClaimActivityType;

import java.time.Instant;
import java.util.UUID;

public record ClaimActivityResponse(UUID id, ClaimActivityType type, String actor, String details,
                                    Instant createdAt) {
    static ClaimActivityResponse from(ClaimActivity activity) {
        String actor = switch (activity.type()) {
            case SUBMITTED, INFORMATION_PROVIDED -> "CLAIMANT";
            default -> activity.actor();
        };
        return new ClaimActivityResponse(activity.id(), activity.type(), actor, activity.details(),
                activity.createdAt());
    }
}
