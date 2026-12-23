package com.hms.modules.staff.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.staff.entity.StaffInvitation;

public interface StaffInvitationRepository extends JpaRepository<StaffInvitation, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from StaffInvitation i where i.id = :id")
    Optional<StaffInvitation> findByIdForUpdate(@Param("id") UUID id);

    Optional<StaffInvitation> findByTokenHash(String tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from StaffInvitation i where i.tokenHash = :hash")
    Optional<StaffInvitation> findByTokenHashForUpdate(@Param("hash") String hash);

    boolean existsByOrganizationIdAndEmailAndStatus(UUID organizationId, String email, String status);

    boolean existsByBranchIdAndEmailAndStatus(UUID branchId, String email, String status);

    List<StaffInvitation> findByUserId(UUID userId);

    Optional<StaffInvitation> findFirstByUserIdAndStatus(UUID userId, String status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from StaffInvitation i where i.userId = :userId "
            + "and i.organizationId = :organizationId and i.branchId in :branchIds "
            + "order by i.createdAt desc")
    List<StaffInvitation> findByUserIdAndOrganizationIdAndBranchIdInForUpdate(
            @Param("userId") UUID userId,
            @Param("organizationId") UUID organizationId,
            @Param("branchIds") Collection<UUID> branchIds);

    Optional<StaffInvitation> findFirstByUserIdAndRoleCodeIgnoreCaseOrderByCreatedAtDesc(UUID userId, String roleCode);

    List<StaffInvitation> findByBranchIdAndStatus(UUID branchId, String status);

    @Query("select i from StaffInvitation i where i.branchId in :branchIds order by i.createdAt desc")
    List<StaffInvitation> findByBranchIdInOrderByCreatedAtDesc(@Param("branchIds") Collection<UUID> branchIds);

    long countByBranchIdInAndStatus(Collection<UUID> branchIds, String status);

    long countByBranchIdInAndStatusInAndExpiresAtBefore(Collection<UUID> branchIds,
                                                        Collection<String> statuses,
                                                        Instant cutoff);

    long countByBranchIdAndStatus(UUID branchId, String status);

    List<StaffInvitation> findByStatusAndExpiresAtBefore(String status, Instant cutoff);

    List<StaffInvitation> findByBranchIdInAndStatus(Collection<UUID> branchIds, String status);
}
