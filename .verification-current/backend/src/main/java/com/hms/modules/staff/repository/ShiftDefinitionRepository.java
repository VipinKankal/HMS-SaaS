package com.hms.modules.staff.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.staff.entity.ShiftDefinition;

public interface ShiftDefinitionRepository extends JpaRepository<ShiftDefinition, UUID> {

    Optional<ShiftDefinition> findFirstByBranchIdAndCodeAndStatus(UUID branchId, String code, String status);

    Optional<ShiftDefinition> findByIdAndBranchId(UUID id, UUID branchId);

    List<ShiftDefinition> findByBranchIdAndStatusOrderByCodeAsc(UUID branchId, String status);

    List<ShiftDefinition> findByBranchIdInAndStatus(Collection<UUID> branchIds, String status);

    boolean existsByBranchIdAndCode(UUID branchId, String code);
}
