package com.hms.modules.subscription.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.subscription.entity.Subscription;
public interface SubscriptionRepository extends JpaRepository<Subscription, UUID> {

    long countByPlanId(UUID planId);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select s from Subscription s where s.id=:id")
    Optional<Subscription> findForUpdate(@org.springframework.data.repository.query.Param("id") UUID id);

    List<Subscription> findByOrganizationIdOrderByCreatedAtDesc(UUID organizationId);

    List<Subscription> findByBranchIdAndStatus(UUID branchId, String status);

    Optional<Subscription> findFirstByBranchIdAndStatusIn(UUID branchId, Collection<String> statuses);

    Optional<Subscription> findFirstByOrganizationIdAndBranchIdAndStatusInOrderByStartAtDesc(
            UUID organizationId, UUID branchId, Collection<String> statuses);

    Optional<Subscription> findFirstByOrganizationIdAndBranchIdIsNullAndStatusInOrderByStartAtDesc(
            UUID organizationId, Collection<String> statuses);

    boolean existsByOrganizationIdAndBranchIdIsNullAndStatusIn(UUID organizationId, Collection<String> statuses);

    boolean existsByOrganizationIdAndBranchIdAndStatusIn(UUID organizationId, UUID branchId,
                                                          Collection<String> statuses);

    Optional<Subscription> findFirstByOrganizationIdAndStatusIn(UUID organizationId, Collection<String> statuses);

    Page<Subscription> findByOrganizationId(UUID organizationId, Pageable pageable);

    Page<Subscription> findByOrganizationIdAndStatus(UUID organizationId, String status, Pageable pageable);

    Page<Subscription> findByOrganizationIdIn(Collection<UUID> organizationIds, Pageable pageable);

    Page<Subscription> findByOrganizationIdInAndStatus(Collection<UUID> organizationIds, String status, Pageable pageable);

    Page<Subscription> findByStatus(String status, Pageable pageable);

    List<Subscription> findByStatus(String status);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    List<Subscription> findByStatusInAndCurrentPeriodEndBefore(Collection<String> statuses, Instant cutoff);
}
