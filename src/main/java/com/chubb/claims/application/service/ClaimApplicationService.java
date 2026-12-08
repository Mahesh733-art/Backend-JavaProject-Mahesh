package com.chubb.claims.application.service;

import com.chubb.claims.application.port.in.ClaimUseCases;
import com.chubb.claims.application.port.out.ClaimActivityRepositoryPort;
import com.chubb.claims.application.port.out.ClaimEventPort;
import com.chubb.claims.application.port.out.ClaimPage;
import com.chubb.claims.application.port.out.ClaimRepositoryPort;
import com.chubb.claims.application.port.out.ClaimSearch;
import com.chubb.claims.application.port.out.WorkloadRow;
import com.chubb.claims.application.exception.ClaimAccessDeniedException;
import com.chubb.claims.application.exception.ClaimNotFoundException;
import com.chubb.claims.domain.Claim;
import com.chubb.claims.domain.ClaimActivity;
import com.chubb.claims.domain.ClaimActivityType;
import com.chubb.claims.domain.ClaimDecision;
import com.chubb.claims.domain.Market;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class ClaimApplicationService implements ClaimUseCases {
    private final ClaimRepositoryPort claims;
    private final ClaimActivityRepositoryPort activities;
    private final ClaimEventPort events;
    private final Clock clock;

    public ClaimApplicationService(ClaimRepositoryPort claims, ClaimActivityRepositoryPort activities,
                                   ClaimEventPort events, Clock clock) {
        this.claims = claims;
        this.activities = activities;
        this.events = events;
        this.clock = clock;
    }

    @Override
    public Claim submit(SubmitClaimCommand command, String claimantEmail) {
        Instant now = clock.instant();
        Claim claim = Claim.submit(command.claimantName(), claimantEmail, command.market(), command.type(),
                command.incidentDate(), command.incidentDescription(), command.currency(),
                command.estimatedLiability(), now);
        claims.save(claim);
        addActivity(claim, ClaimActivityType.SUBMITTED, claimantEmail, "Claim submitted", now);
        return claim;
    }

    @Override
    @Transactional(readOnly = true)
    public Claim get(UUID id, String actor, AccessLevel accessLevel) {
        return findClaimForActor(id, actor, accessLevel);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ClaimActivity> activities(UUID id, String actor, AccessLevel accessLevel) {
        findClaimForActor(id, actor, accessLevel);
        return activities.findByClaimId(id);
    }

    @Override
    @Transactional(readOnly = true)
    public ClaimPage search(ClaimSearch search) {
        return claims.search(new ClaimSearch(search.status(), search.market(), normalize(search.officerId()),
                search.page(), search.size()));
    }

    @Override
    public Claim assign(UUID id, String assignedBy, String officerId) {
        Claim claim = findClaim(id);
        Instant now = clock.instant();
        claim.assignTo(officerId, now);
        claim = claims.save(claim);
        addActivity(claim, ClaimActivityType.ASSIGNED, assignedBy, "Assigned to " + officerId, now);
        return claim;
    }

    @Override
    public Claim pickUp(UUID id, String officerId) {
        Claim claim = findClaim(id);
        Instant now = clock.instant();
        claim.pickUp(officerId, now);
        claim = claims.save(claim);
        addActivity(claim, ClaimActivityType.ASSIGNED, officerId, "Picked up by " + officerId, now);
        return claim;
    }

    @Override
    public Claim startReview(UUID id, String officerId, String details) {
        Claim claim = findClaim(id);
        Instant now = clock.instant();
        claim.startReview(officerId, now);
        claim = claims.save(claim);
        addActivity(claim, ClaimActivityType.REVIEW_STARTED, officerId, details, now);
        return claim;
    }

    @Override
    public Claim requestInformation(UUID id, String officerId, String details) {
        Claim claim = findClaim(id);
        Instant now = clock.instant();
        claim.requestInformation(officerId, now);
        claim = claims.save(claim);
        addActivity(claim, ClaimActivityType.INFORMATION_REQUESTED, officerId, details, now);
        return claim;
    }

    @Override
    public Claim provideInformation(UUID id, String claimantEmail, String details) {
        Claim claim = findClaimForActor(id, claimantEmail, AccessLevel.CLAIMANT);
        Instant now = clock.instant();
        claim.provideInformation(now);
        claim = claims.save(claim);
        addActivity(claim, ClaimActivityType.INFORMATION_PROVIDED, claim.getClaimantEmail(), details, now);
        return claim;
    }

    @Override
    public Claim decide(UUID id, String officerId, ClaimDecision decision, String rationale) {
        Claim claim = findClaim(id);
        Instant now = clock.instant();
        claim.decide(officerId, decision, now);
        claim = claims.save(claim);
        ClaimActivityType type = decision == ClaimDecision.APPROVE
                ? ClaimActivityType.APPROVED : ClaimActivityType.REJECTED;
        addActivity(claim, type, officerId, rationale, now);
        return claim;
    }

    @Override
    public Claim settle(UUID id, String officerId, BigDecimal amount) {
        Claim claim = findClaim(id);
        Instant now = clock.instant();
        claim.settle(officerId, amount, now);
        claim = claims.save(claim);
        addActivity(claim, ClaimActivityType.SETTLED, officerId,
                "Settled " + amount.toPlainString() + " " + claim.getCurrency(), now);
        return claim;
    }

    @Override
    @Transactional(readOnly = true)
    public List<WorkloadRow> workload(Market market, String officerId) {
        return claims.workload(market, normalize(officerId));
    }

    private Claim findClaim(UUID id) {
        return claims.findById(id).orElseThrow(() -> new ClaimNotFoundException(id));
    }

    private Claim findClaimForActor(UUID id, String actor, AccessLevel level) {
        Claim claim = findClaim(id);
        boolean allowed = switch (level) {
            case CLAIMANT -> claim.getClaimantEmail().equalsIgnoreCase(actor);
            case CLAIMS_OFFICER -> claim.getAssignedOfficer() != null
                    && claim.getAssignedOfficer().equalsIgnoreCase(actor);
            case CLAIMS_MANAGER -> true;
        };
        if (!allowed) {
            throw new ClaimAccessDeniedException();
        }
        return claim;
    }

    private void addActivity(Claim claim, ClaimActivityType type, String actor, String details, Instant now) {
        activities.save(new ClaimActivity(UUID.randomUUID(), claim.getId(), type, actor, details, now));
        events.record(ClaimEventPort.ClaimLifecycleEvent.from(claim, type, now));
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
