package com.hms.modules.branch.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.branch.entity.BranchSetting;
public interface BranchSettingRepository extends JpaRepository<BranchSetting, UUID> {

    Optional<BranchSetting> findByBranchId(UUID branchId);
}