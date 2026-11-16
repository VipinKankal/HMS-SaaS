package com.hms.modules.timeline.repository;

import com.hms.modules.timeline.entity.BranchSetupStep;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.UUID;
import java.util.List;
import java.util.Optional;

@Repository
public interface BranchSetupStepRepository extends JpaRepository<BranchSetupStep, UUID> {

    List<BranchSetupStep> findByBranchIdOrderByStepNumberAsc(UUID branchId);

    Optional<BranchSetupStep> findByBranchIdAndStepNumber(UUID branchId, Integer stepNumber);

    boolean existsByBranchId(UUID branchId);
}
