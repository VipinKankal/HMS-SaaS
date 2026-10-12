package com.hms.branch;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface BranchSettingRepository extends JpaRepository<BranchSetting, UUID> {

    Optional<BranchSetting> findByBranchId(UUID branchId);
}