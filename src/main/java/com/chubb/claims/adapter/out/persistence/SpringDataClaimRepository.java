package com.chubb.claims.adapter.out.persistence;

import com.chubb.claims.domain.ClaimStatus;
import com.chubb.claims.domain.Market;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

interface SpringDataClaimRepository extends JpaRepository<ClaimEntity, UUID> {
    @Query("""
            select c from ClaimEntity c
            where (:status is null or c.status = :status)
              and (:market is null or c.market = :market)
              and (:officer is null or c.assignedOfficer = :officer)
            """)
    Page<ClaimEntity> search(@Param("status") ClaimStatus status, @Param("market") Market market,
                             @Param("officer") String officer, Pageable pageable);

    interface WorkloadProjection {
        Market getMarket();
        String getCurrency();
        String getAssignedOfficer();
        ClaimStatus getStatus();
        Long getClaimCount();
        java.math.BigDecimal getExposure();
    }

    @Query("""
            select c.market as market, c.currency as currency, c.assignedOfficer as assignedOfficer,
                   c.status as status, count(c.id) as claimCount, sum(c.estimatedLiability) as exposure
            from ClaimEntity c
            where c.status not in :closedStatuses
              and (:market is null or c.market = :market)
              and (:officer is null or c.assignedOfficer = :officer)
            group by c.market, c.currency, c.assignedOfficer, c.status
            order by c.market, c.currency, c.assignedOfficer, c.status
            """)
    List<WorkloadProjection> summarize(@Param("closedStatuses") List<ClaimStatus> closedStatuses,
                                      @Param("market") Market market, @Param("officer") String officer);
}
