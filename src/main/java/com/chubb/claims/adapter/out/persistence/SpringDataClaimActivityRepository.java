package com.chubb.claims.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

interface SpringDataClaimActivityRepository extends JpaRepository<ClaimActivityEntity, UUID> {
    List<ClaimActivityEntity> findByClaimIdOrderByCreatedAtAsc(UUID claimId);
}
