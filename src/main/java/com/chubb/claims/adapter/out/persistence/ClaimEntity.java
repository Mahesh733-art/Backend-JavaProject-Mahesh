package com.chubb.claims.adapter.out.persistence;

import com.chubb.claims.domain.Claim;
import com.chubb.claims.domain.ClaimStatus;
import com.chubb.claims.domain.ClaimType;
import com.chubb.claims.domain.Market;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "claims", indexes = {
        @Index(name = "idx_claims_status_submitted", columnList = "status, submitted_at"),
        @Index(name = "idx_claims_market_status", columnList = "market, status"),
        @Index(name = "idx_claims_officer_status", columnList = "assigned_officer, status")
})
public class ClaimEntity {
    @Id
    private UUID id;
    @Column(name = "claim_number", nullable = false, unique = true, length = 40)
    private String claimNumber;
    @Column(name = "claimant_name", nullable = false, length = 120)
    private String claimantName;
    @Column(name = "claimant_email", nullable = false, length = 254)
    private String claimantEmail;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 2)
    private Market market;
    @Enumerated(EnumType.STRING)
    @Column(name = "claim_type", nullable = false, length = 20)
    private ClaimType type;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ClaimStatus status;
    @Column(name = "incident_date", nullable = false)
    private LocalDate incidentDate;
    @Column(name = "incident_description", nullable = false, length = 2000)
    private String incidentDescription;
    @Column(name = "assigned_officer", length = 120)
    private String assignedOfficer;
    @Column(nullable = false, length = 3)
    private String currency;
    @Column(name = "estimated_liability", nullable = false, precision = 19, scale = 4)
    private BigDecimal estimatedLiability;
    @Column(name = "settlement_amount", precision = 19, scale = 4)
    private BigDecimal settlementAmount;
    @Column(name = "submitted_at", nullable = false)
    private Instant submittedAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
    @Version
    @Column(nullable = false)
    private long version;

    protected ClaimEntity() {
    }

    static ClaimEntity from(Claim claim) {
        ClaimEntity entity = new ClaimEntity();
        entity.id = claim.getId();
        entity.claimNumber = claim.getClaimNumber();
        entity.claimantName = claim.getClaimantName();
        entity.claimantEmail = claim.getClaimantEmail();
        entity.market = claim.getMarket();
        entity.type = claim.getType();
        entity.status = claim.getStatus();
        entity.incidentDate = claim.getIncidentDate();
        entity.incidentDescription = claim.getIncidentDescription();
        entity.assignedOfficer = claim.getAssignedOfficer();
        entity.currency = claim.getCurrency();
        entity.estimatedLiability = claim.getEstimatedLiability();
        entity.settlementAmount = claim.getSettlementAmount();
        entity.submittedAt = claim.getSubmittedAt();
        entity.updatedAt = claim.getUpdatedAt();
        entity.version = claim.getVersion();
        return entity;
    }

    Claim toDomain() {
        return Claim.restore(id, claimNumber, claimantName, claimantEmail, market, type, status,
                incidentDate, incidentDescription, assignedOfficer, currency, estimatedLiability,
                settlementAmount, submittedAt, updatedAt, version);
    }
}
