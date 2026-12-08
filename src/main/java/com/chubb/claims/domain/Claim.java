package com.chubb.claims.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;

public class Claim {
    private final UUID id;
    private final String claimNumber;
    private final String claimantName;
    private final String claimantEmail;
    private final Market market;
    private final ClaimType type;
    private final LocalDate incidentDate;
    private final String incidentDescription;
    private final String currency;
    private final BigDecimal estimatedLiability;
    private final Instant submittedAt;
    private ClaimStatus status;
    private String assignedOfficer;
    private BigDecimal settlementAmount;
    private Instant updatedAt;
    private long version;

    private Claim(UUID id, String claimNumber, String claimantName, String claimantEmail,
                  Market market, ClaimType type, ClaimStatus status, LocalDate incidentDate,
                  String incidentDescription, String assignedOfficer, String currency,
                  BigDecimal estimatedLiability, BigDecimal settlementAmount, Instant submittedAt,
                  Instant updatedAt, long version) {
        this.id = id;
        this.claimNumber = claimNumber;
        this.claimantName = claimantName;
        this.claimantEmail = claimantEmail;
        this.market = market;
        this.type = type;
        this.status = status;
        this.incidentDate = incidentDate;
        this.incidentDescription = incidentDescription;
        this.assignedOfficer = assignedOfficer;
        this.currency = currency;
        this.estimatedLiability = estimatedLiability;
        this.settlementAmount = settlementAmount;
        this.submittedAt = submittedAt;
        this.updatedAt = updatedAt;
        this.version = version;
    }

    public static Claim submit(String claimantName, String claimantEmail, Market market, ClaimType type,
                               LocalDate incidentDate, String incidentDescription, String currency,
                               BigDecimal estimatedLiability, Instant now) {
        UUID id = UUID.randomUUID();
        return new Claim(id, "CLM-" + id.toString().toUpperCase(Locale.ROOT), claimantName,
                claimantEmail, market, type, ClaimStatus.SUBMITTED, incidentDate, incidentDescription,
                null, currency, estimatedLiability, null, now, now, 0);
    }

    public static Claim restore(UUID id, String claimNumber, String claimantName, String claimantEmail,
                                Market market, ClaimType type, ClaimStatus status, LocalDate incidentDate,
                                String incidentDescription, String assignedOfficer, String currency,
                                BigDecimal estimatedLiability, BigDecimal settlementAmount,
                                Instant submittedAt, Instant updatedAt, long version) {
        return new Claim(id, claimNumber, claimantName, claimantEmail, market, type, status,
                incidentDate, incidentDescription, assignedOfficer, currency, estimatedLiability,
                settlementAmount, submittedAt, updatedAt, version);
    }

    public void assignTo(String officerId, Instant now) {
        if (status != ClaimStatus.SUBMITTED && status != ClaimStatus.IN_REVIEW) {
            throw invalidTransition("Assignment");
        }
        assignedOfficer = requireOfficer(officerId);
        touch(now);
    }

    public void pickUp(String officerId, Instant now) {
        if (status != ClaimStatus.SUBMITTED || assignedOfficer != null) {
            throw new InvalidClaimTransitionException("Claim is not available for pickup");
        }
        assignedOfficer = requireOfficer(officerId);
        touch(now);
    }

    public void startReview(String officerId, Instant now) {
        requireAssignedOfficer(officerId);
        if (status != ClaimStatus.SUBMITTED) {
            throw invalidTransition("Starting review");
        }
        status = ClaimStatus.IN_REVIEW;
        touch(now);
    }

    public void requestInformation(String officerId, Instant now) {
        requireAssignedOfficer(officerId);
        if (status != ClaimStatus.IN_REVIEW) {
            throw invalidTransition("Requesting information");
        }
        status = ClaimStatus.AWAITING_INFORMATION;
        touch(now);
    }

    public void provideInformation(Instant now) {
        if (status != ClaimStatus.AWAITING_INFORMATION) {
            throw invalidTransition("Providing information");
        }
        status = ClaimStatus.IN_REVIEW;
        touch(now);
    }

    public void decide(String officerId, ClaimDecision decision, Instant now) {
        requireAssignedOfficer(officerId);
        if (status != ClaimStatus.IN_REVIEW) {
            throw invalidTransition("Deciding a claim");
        }
        status = decision == ClaimDecision.APPROVE ? ClaimStatus.APPROVED : ClaimStatus.REJECTED;
        touch(now);
    }

    public void settle(String officerId, BigDecimal amount, Instant now) {
        requireAssignedOfficer(officerId);
        if (status != ClaimStatus.APPROVED) {
            throw invalidTransition("Settling a claim");
        }
        settlementAmount = amount;
        status = ClaimStatus.SETTLED;
        touch(now);
    }

    private String requireOfficer(String officerId) {
        if (officerId == null || officerId.isBlank()) {
            throw new IllegalArgumentException("Officer ID must not be blank");
        }
        return officerId.trim();
    }

    private void requireAssignedOfficer(String officerId) {
        if (assignedOfficer == null || !assignedOfficer.equalsIgnoreCase(officerId)) {
            throw new InvalidClaimTransitionException("Only the assigned officer can perform this action");
        }
    }

    private InvalidClaimTransitionException invalidTransition(String action) {
        return new InvalidClaimTransitionException(action + " is not allowed while claim is " + status);
    }

    private void touch(Instant now) {
        updatedAt = now;
    }

    public UUID getId() { return id; }
    public String getClaimNumber() { return claimNumber; }
    public String getClaimantName() { return claimantName; }
    public String getClaimantEmail() { return claimantEmail; }
    public Market getMarket() { return market; }
    public ClaimType getType() { return type; }
    public ClaimStatus getStatus() { return status; }
    public LocalDate getIncidentDate() { return incidentDate; }
    public String getIncidentDescription() { return incidentDescription; }
    public String getAssignedOfficer() { return assignedOfficer; }
    public String getCurrency() { return currency; }
    public BigDecimal getEstimatedLiability() { return estimatedLiability; }
    public BigDecimal getSettlementAmount() { return settlementAmount; }
    public Instant getSubmittedAt() { return submittedAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }
}
