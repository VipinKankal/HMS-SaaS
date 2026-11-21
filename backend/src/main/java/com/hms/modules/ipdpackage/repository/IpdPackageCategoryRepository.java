package com.hms.modules.ipdpackage.repository;

import com.hms.modules.ipdpackage.entity.IpdPackageCategory;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IpdPackageCategoryRepository extends JpaRepository<IpdPackageCategory, UUID> {
    Page<IpdPackageCategory> findByOrganizationIdAndBranchIdAndDeletedAtIsNull(
            UUID organizationId, UUID branchId, Pageable pageable);

    Page<IpdPackageCategory> findByOrganizationIdAndBranchIdAndStatusAndDeletedAtIsNull(
            UUID organizationId, UUID branchId, String status, Pageable pageable);

    Optional<IpdPackageCategory> findByIdAndOrganizationIdAndBranchIdAndDeletedAtIsNull(
            UUID id, UUID organizationId, UUID branchId);

    Optional<IpdPackageCategory> findByOrganizationIdAndBranchIdAndNameIgnoreCaseAndStatusAndDeletedAtIsNull(
            UUID organizationId, UUID branchId, String name, String status);

    boolean existsByOrganizationIdAndBranchIdAndNameIgnoreCaseAndDeletedAtIsNull(
            UUID organizationId, UUID branchId, String name);

    boolean existsByOrganizationIdAndBranchIdAndNameIgnoreCaseAndIdNotAndDeletedAtIsNull(
            UUID organizationId, UUID branchId, String name, UUID id);
}
