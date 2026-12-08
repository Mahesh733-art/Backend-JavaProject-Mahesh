package com.chubb.claims.application.port.in;

import com.chubb.claims.application.port.out.ClaimPage;
import com.chubb.claims.application.port.out.ClaimSearch;
import com.chubb.claims.application.port.out.WorkloadRow;
import com.chubb.claims.domain.Claim;
import com.chubb.claims.domain.ClaimActivity;
import com.chubb.claims.domain.ClaimDecision;
import com.chubb.claims.domain.ClaimType;
import com.chubb.claims.domain.Market;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface ClaimUseCases {
    Claim submit(SubmitClaimCommand command, String claimantEmail);
    Claim get(UUID id, String actor, AccessLevel accessLevel);
    List<ClaimActivity> activities(UUID id, String actor, AccessLevel accessLevel);
    ClaimPage search(ClaimSearch search);
    Claim assign(UUID id, String assignedBy, String officerId);
    Claim pickUp(UUID id, String officerId);
    Claim startReview(UUID id, String officerId, String details);
    Claim requestInformation(UUID id, String officerId, String details);
    Claim provideInformation(UUID id, String claimantEmail, String details);
    Claim decide(UUID id, String officerId, ClaimDecision decision, String rationale);
    Claim settle(UUID id, String officerId, BigDecimal amount);
    List<WorkloadRow> workload(Market market, String officerId);

    record SubmitClaimCommand(String claimantName, Market market, ClaimType type, LocalDate incidentDate,
                              String incidentDescription, String currency, BigDecimal estimatedLiability) {
    }

    enum AccessLevel {
        CLAIMANT,
        CLAIMS_OFFICER,
        CLAIMS_MANAGER
    }
}
