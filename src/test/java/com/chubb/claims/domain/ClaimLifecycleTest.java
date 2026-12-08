package com.chubb.claims.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ClaimLifecycleTest {
    @Test
    void movesThroughInformationRequestApprovalAndSettlement() {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        Claim claim = Claim.submit("Alex", "alex@example.com", Market.SG, ClaimType.MOTOR,
                LocalDate.of(2025, 12, 1), "Vehicle damage", "SGD", new BigDecimal("1500"), now);

        claim.pickUp("officer-1", now);
        claim.startReview("officer-1", now);
        claim.requestInformation("officer-1", now);
        claim.provideInformation(now);
        claim.decide("officer-1", ClaimDecision.APPROVE, now);
        claim.settle("officer-1", new BigDecimal("1250"), now);

        assertEquals(ClaimStatus.SETTLED, claim.getStatus());
        assertEquals(new BigDecimal("1250"), claim.getSettlementAmount());
    }

    @Test
    void rejectsPickupForAlreadyAssignedClaim() {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        Claim claim = Claim.submit("Alex", "alex@example.com", Market.SG, ClaimType.MOTOR,
                LocalDate.of(2025, 12, 1), "Vehicle damage", "SGD", BigDecimal.ZERO, now);
        claim.pickUp("officer-1", now);

        assertThrows(InvalidClaimTransitionException.class, () -> claim.pickUp("officer-2", now));
    }

    @Test
    void onlyAssignedOfficerCanStartReview() {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        Claim claim = Claim.submit("Alex", "alex@example.com", Market.SG, ClaimType.MOTOR,
                LocalDate.of(2025, 12, 1), "Vehicle damage", "SGD", BigDecimal.ZERO, now);
        claim.pickUp("officer-1", now);

        assertThrows(InvalidClaimTransitionException.class, () -> claim.startReview("officer-2", now));
    }
}
