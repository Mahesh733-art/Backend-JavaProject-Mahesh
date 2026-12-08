package com.chubb.claims.adapter.in.web;

import com.chubb.claims.application.port.out.WorkloadRow;
import com.chubb.claims.domain.ClaimStatus;
import com.chubb.claims.domain.Market;

import java.math.BigDecimal;

public record WorkloadResponse(Market market, String currency, String assignedOfficer,
                               ClaimStatus status, long claimCount, BigDecimal exposure) {
    static WorkloadResponse from(WorkloadRow row) {
        return new WorkloadResponse(row.market(), row.currency(), row.assignedOfficer(),
                row.status(), row.claimCount(), row.exposure());
    }
}
