package com.hms.modules.invitation.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.invitation.entity.HospitalOwnerInvitation;

public interface HospitalOwnerInvitationRepository extends JpaRepository<HospitalOwnerInvitation, UUID> {

    Optional<HospitalOwnerInvitation> findByTokenHash(String tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from HospitalOwnerInvitation i where i.tokenHash = :hash")
    Optional<HospitalOwnerInvitation> findByTokenHashForUpdate(@Param("hash") String hash);

    Page<HospitalOwnerInvitation> findByOrganizationId(UUID organizationId, Pageable pageable);

    Page<HospitalOwnerInvitation> findByOrganizationIdAndStatus(UUID organizationId, String status, Pageable pageable);

    boolean existsByOrganizationIdAndEmailAndStatus(UUID organizationId, String email, String status);

    boolean existsByBranchIdAndRoleCodeAndStatusIn(UUID branchId, String roleCode, java.util.Collection<String> statuses);
}
