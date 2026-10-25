package com.hms.modules.master.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

import com.hms.modules.master.entity.Department;
public interface DepartmentRepository extends JpaRepository<Department, UUID> {

    Page<Department> findByBranchId(UUID branchId, Pageable pageable);

    Page<Department> findByBranchIdAndStatus(UUID branchId, String status, Pageable pageable);

    java.util.List<Department> findByBranchIdAndStatus(UUID branchId, String status);

    boolean existsByBranchIdAndCodeIgnoreCase(UUID branchId, String code);

    boolean existsByBranchIdAndCodeIgnoreCaseAndIdNot(UUID branchId, String code, UUID id);

    boolean existsByIdAndOrganizationIdAndBranchId(UUID id, UUID organizationId, UUID branchId);
}
