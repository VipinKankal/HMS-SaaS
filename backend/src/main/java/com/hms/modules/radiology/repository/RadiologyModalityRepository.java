package com.hms.modules.radiology.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

import com.hms.modules.radiology.entity.RadiologyModality;
public interface RadiologyModalityRepository extends JpaRepository<RadiologyModality, UUID> {

    Page<RadiologyModality> findByStatus(String status, Pageable pageable);

    boolean existsByOrganizationIdAndCodeIgnoreCase(UUID organizationId, String code);

    boolean existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(UUID organizationId, String code, UUID id);

    Page<RadiologyModality> findByOrganizationIdAndBranchIdAndStatus(UUID organizationId, UUID branchId, String status, Pageable pageable);

    boolean existsByOrganizationIdAndBranchIdAndNameIgnoreCase(UUID organizationId, UUID branchId, String name);

    boolean existsByOrganizationIdAndBranchIdAndCodeIgnoreCase(UUID organizationId, UUID branchId, String code);

    boolean existsByOrganizationIdAndBranchIdAndCodeIgnoreCaseAndIdNot(UUID organizationId, UUID branchId, String code, UUID id);
}
