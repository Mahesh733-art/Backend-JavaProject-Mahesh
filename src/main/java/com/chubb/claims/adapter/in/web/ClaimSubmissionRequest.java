package com.chubb.claims.adapter.in.web;

import com.chubb.claims.domain.ClaimType;
import com.chubb.claims.domain.Market;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ClaimSubmissionRequest(
        @NotBlank @Size(max = 120) String claimantName,
        @NotNull Market market,
        @NotNull ClaimType type,
        @NotNull @PastOrPresent LocalDate incidentDate,
        @NotBlank @Size(max = 2000) String incidentDescription,
        @NotBlank @Pattern(regexp = "[A-Z]{3}") String currency,
        @NotNull @DecimalMin("0.00") @Digits(integer = 15, fraction = 4) BigDecimal estimatedLiability) {
}
