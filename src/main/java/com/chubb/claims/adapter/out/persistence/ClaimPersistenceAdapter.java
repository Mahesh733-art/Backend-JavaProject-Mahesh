package com.chubb.claims.adapter.out.persistence;

import com.chubb.claims.application.port.out.ClaimPage;
import com.chubb.claims.application.port.out.ClaimRepositoryPort;
import com.chubb.claims.application.port.out.ClaimSearch;
import com.chubb.claims.application.port.out.WorkloadRow;
import com.chubb.claims.domain.Claim;
import com.chubb.claims.domain.ClaimStatus;
import com.chubb.claims.domain.Market;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
class ClaimPersistenceAdapter implements ClaimRepositoryPort {
    private final SpringDataClaimRepository repository;

    ClaimPersistenceAdapter(SpringDataClaimRepository repository) {
        this.repository = repository;
    }

    @Override
    public Claim save(Claim claim) {
        return repository.save(ClaimEntity.from(claim)).toDomain();
    }

    @Override
    public Optional<Claim> findById(UUID id) {
        return repository.findById(id).map(ClaimEntity::toDomain);
    }

    @Override
    public ClaimPage search(ClaimSearch criteria) {
        var page = repository.search(criteria.status(), criteria.market(), criteria.officerId(),
                PageRequest.of(criteria.page(), criteria.size(), Sort.by(Sort.Direction.DESC, "submittedAt")));
        return new ClaimPage(page.getContent().stream().map(ClaimEntity::toDomain).toList(),
                page.getTotalElements(), page.getNumber(), page.getSize());
    }

    @Override
    public List<WorkloadRow> workload(Market market, String officerId) {
        return repository.summarize(List.of(ClaimStatus.REJECTED, ClaimStatus.SETTLED), market, officerId)
                .stream().map(row -> new WorkloadRow(row.getMarket(), row.getCurrency(), row.getAssignedOfficer(),
                        row.getStatus(), row.getClaimCount(), row.getExposure()))
                .toList();
    }
}
