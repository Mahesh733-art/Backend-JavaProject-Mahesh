package com.chubb.claims.application.port.out;

import com.chubb.claims.domain.ClaimActivity;

import java.util.List;
import java.util.UUID;

public interface ClaimActivityRepositoryPort {
    ClaimActivity save(ClaimActivity activity);
    List<ClaimActivity> findByClaimId(UUID claimId);
}
