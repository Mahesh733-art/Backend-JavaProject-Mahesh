package com.chubb.claims.application.port.out;

import com.chubb.claims.domain.Claim;
import com.chubb.claims.domain.Market;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ClaimRepositoryPort {
    Claim save(Claim claim);
    Optional<Claim> findById(UUID id);
    ClaimPage search(ClaimSearch criteria);
    List<WorkloadRow> workload(Market market, String officerId);
}
