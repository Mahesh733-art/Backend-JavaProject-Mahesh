package com.chubb.claims.adapter.in.web;

import com.chubb.claims.domain.ClaimDecision;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

record AssignClaimRequest(@NotBlank @Size(max = 120) String officerId) {
}

record OfficerActionRequest(@NotBlank @Size(max = 2000) String details) {
}

record DecisionRequest(@NotNull ClaimDecision decision, @NotBlank @Size(max = 2000) String rationale) {
}

record SettlementRequest(@NotNull @DecimalMin("0.00") @Digits(integer = 15, fraction = 4) BigDecimal amount) {
}
