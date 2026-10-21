package com.hms.modules.metering.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.metering.entity.VisitUsage;

public interface VisitUsageRepository extends JpaRepository<VisitUsage, UUID> {

    boolean existsByMeteringKey(String meteringKey);

    boolean existsByEncounterIdAndBranchIdAndReversalOfIsNull(UUID encounterId, UUID branchId);

    Optional<VisitUsage> findByMeteringKey(String meteringKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from VisitUsage v where v.meteringKey = :key")
    Optional<VisitUsage> findByMeteringKeyForUpdate(@Param("key") String key);

    long countByOrganizationIdAndBranchIdAndMeteredAtBetween(
            UUID organizationId, UUID branchId, Instant start, Instant end);

    long countByOrganizationIdAndMeteredAtBetween(UUID organizationId, Instant start, Instant end);

    long countBySubscriptionIdAndMeteredAtBetween(UUID subscriptionId, Instant start, Instant end);

    long countByOrganizationIdAndBranchId(UUID organizationId, UUID branchId);

    List<VisitUsage> findByOrganizationIdAndBranchIdAndMeteredAtBetweenOrderByMeteredAtAsc(
            UUID organizationId, UUID branchId, Instant start, Instant end);

    long countByBranchIdAndMeteredAtBetween(UUID branchId, Instant start, Instant end);

    @Query("select v.branchId, count(v) from VisitUsage v where v.organizationId = :orgId "
            + "and v.meteredAt >= :start group by v.branchId order by count(v) desc")
    List<Object[]> countByBranchForPeriod(@Param("orgId") UUID orgId, @Param("start") Instant start);
}
