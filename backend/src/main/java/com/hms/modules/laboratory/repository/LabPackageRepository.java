package com.hms.modules.laboratory.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import com.hms.modules.laboratory.entity.LabPackage;

public interface LabPackageRepository extends JpaRepository<LabPackage, UUID> {

    Optional<LabPackage> findByOrganizationIdAndCodeIgnoreCase(UUID organizationId, String code);

    boolean existsByOrganizationIdAndCodeIgnoreCase(UUID organizationId, String code);

    boolean existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(UUID organizationId, String code, UUID id);

    Page<LabPackage> findByOrganizationId(UUID organizationId, Pageable pageable);

    Page<LabPackage> findByOrganizationIdAndCatalogStatus(UUID organizationId, String catalogStatus, Pageable pageable);

    @Query("select p from LabPackage p where p.organizationId = :org and (:status is null or p.catalogStatus = :status)")
    Page<LabPackage> searchByOrganization(
        @Param("org") UUID org,
        @Param("status") String status,
        Pageable pageable);
}
