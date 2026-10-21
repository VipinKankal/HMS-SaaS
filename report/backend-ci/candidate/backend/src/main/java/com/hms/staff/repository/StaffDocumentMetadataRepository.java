package com.hms.modules.staff.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.staff.entity.StaffDocumentMetadata;

public interface StaffDocumentMetadataRepository extends JpaRepository<StaffDocumentMetadata, UUID> {

    Optional<StaffDocumentMetadata> findByDocumentId(UUID documentId);

    Optional<StaffDocumentMetadata> findByIdAndBranchId(UUID id, UUID branchId);

    List<StaffDocumentMetadata> findByUserIdOrderByCreatedAtDesc(UUID userId);

    List<StaffDocumentMetadata> findByUserIdAndVerificationStatus(UUID userId, String verificationStatus);

    List<StaffDocumentMetadata> findByBranchIdInAndVerificationStatus(
            Collection<UUID> branchIds, String verificationStatus);

    List<StaffDocumentMetadata> findByBranchIdInAndExpiresAtBeforeAndVerificationStatusNot(
            Collection<UUID> branchIds, Instant cutoff, String verificationStatus);

    long countByBranchIdInAndVerificationStatus(Collection<UUID> branchIds, String verificationStatus);

    boolean existsByUserIdAndVerificationStatus(UUID userId, String verificationStatus);

    boolean existsByUserIdAndCategoryAndVerificationStatus(
            UUID userId, String category, String verificationStatus);
}
