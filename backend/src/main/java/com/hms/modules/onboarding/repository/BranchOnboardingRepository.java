package com.hms.modules.onboarding.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.onboarding.entity.BranchOnboarding;

public interface BranchOnboardingRepository extends JpaRepository<BranchOnboarding, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from BranchOnboarding b where b.id = :id")
    Optional<BranchOnboarding> findByIdForUpdate(@Param("id") UUID id);

    List<BranchOnboarding> findByOrganizationIdOrderByCreatedAtDesc(UUID organizationId);

    List<BranchOnboarding> findByOrganizationIdAndStatusOrderByCreatedAtDesc(UUID organizationId, String status);

    List<BranchOnboarding> findByStatusOrderByCreatedAtDesc(String status);

    List<BranchOnboarding> findAllByOrderByCreatedAtDesc();

    Optional<BranchOnboarding> findByBranchIdAndStatusNot(UUID branchId, String status);

    Optional<BranchOnboarding> findByBranchId(UUID branchId);

    Optional<BranchOnboarding> findFirstByBranchIdAndStatusNotOrderByCreatedAtDesc(UUID branchId, String status);

    boolean existsByBranchIdAndStatusNot(UUID branchId, String status);

    Optional<BranchOnboarding> findByOrganizationIdAndAdminEmailAndStatusNot(
            UUID organizationId, String adminEmail, String status);

    boolean existsByOrganizationIdAndAdminEmailAndStatusNot(
            UUID organizationId, String adminEmail, String status);

    Optional<BranchOnboarding> findBySubscriptionId(UUID subscriptionId);

    Optional<BranchOnboarding> findByInvoiceId(UUID invoiceId);
}
