package com.hms.master;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface DepartmentRepository extends JpaRepository<Department, UUID> {

    Page<Department> findByBranchId(UUID branchId, Pageable pageable);

    Page<Department> findByBranchIdAndStatus(UUID branchId, String status, Pageable pageable);

    boolean existsByBranchIdAndCodeIgnoreCase(UUID branchId, String code);

    boolean existsByBranchIdAndCodeIgnoreCaseAndIdNot(UUID branchId, String code, UUID id);
}
