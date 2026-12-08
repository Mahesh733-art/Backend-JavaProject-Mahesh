package com.chubb.claims.application.port.out;

import com.chubb.claims.domain.ClaimStatus;
import com.chubb.claims.domain.Market;

import java.math.BigDecimal;

public record WorkloadRow(Market market, String currency, String assignedOfficer,
                          ClaimStatus status, long claimCount, BigDecimal exposure) {
}
