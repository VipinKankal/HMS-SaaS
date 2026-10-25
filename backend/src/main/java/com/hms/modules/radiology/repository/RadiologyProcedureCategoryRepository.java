package com.hms.modules.radiology.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

import com.hms.modules.radiology.entity.RadiologyProcedureCategory;
public interface RadiologyProcedureCategoryRepository extends JpaRepository<RadiologyProcedureCategory, UUID> {

    Page<RadiologyProcedureCategory> findByStatus(String status, Pageable pageable);

    Page<RadiologyProcedureCategory> findByOrganizationId(UUID organizationId, Pageable pageable);

    Page<RadiologyProcedureCategory> findByOrganizationIdAndStatus(UUID organizationId, String status, Pageable pageable);

    boolean existsByOrganizationIdAndCodeIgnoreCase(UUID organizationId, String code);

    boolean existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(UUID organizationId, String code, UUID id);
}