package com.chubb.claims.adapter.out.persistence;

import com.chubb.claims.application.port.out.ClaimActivityRepositoryPort;
import com.chubb.claims.domain.ClaimActivity;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
class ClaimActivityPersistenceAdapter implements ClaimActivityRepositoryPort {
    private final SpringDataClaimActivityRepository repository;

    ClaimActivityPersistenceAdapter(SpringDataClaimActivityRepository repository) {
        this.repository = repository;
    }

    @Override
    public ClaimActivity save(ClaimActivity activity) {
        return repository.save(ClaimActivityEntity.from(activity)).toDomain();
    }

    @Override
    public List<ClaimActivity> findByClaimId(UUID claimId) {
        return repository.findByClaimIdOrderByCreatedAtAsc(claimId).stream()
                .map(ClaimActivityEntity::toDomain).toList();
    }
}
