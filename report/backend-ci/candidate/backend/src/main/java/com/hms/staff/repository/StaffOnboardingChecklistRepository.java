package com.hms.modules.staff.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.staff.entity.StaffOnboardingChecklist;

public interface StaffOnboardingChecklistRepository extends JpaRepository<StaffOnboardingChecklist, UUID> {

    Optional<StaffOnboardingChecklist> findByUserId(UUID userId);

    Optional<StaffOnboardingChecklist> findByIdAndBranchId(UUID id, UUID branchId);

    List<StaffOnboardingChecklist> findByBranchId(UUID branchId);

    List<StaffOnboardingChecklist> findByBranchIdIn(Collection<UUID> branchIds);

    long countByBranchIdInAndOrientationCompletedFalse(Collection<UUID> branchIds);
}
