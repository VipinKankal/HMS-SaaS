package com.hms.ipd;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface WardRepository extends JpaRepository<Ward, UUID> {

    Page<Ward> findByBranchId(UUID branchId, Pageable pageable);

    Page<Ward> findByBranchIdAndStatus(UUID branchId, String status, Pageable pageable);

    Page<Ward> findByStatus(String status, Pageable pageable);

    boolean existsByBranchIdAndCodeIgnoreCase(UUID branchId, String code);

    boolean existsByBranchIdAndCodeIgnoreCaseAndIdNot(UUID branchId, String code, UUID id);
}
