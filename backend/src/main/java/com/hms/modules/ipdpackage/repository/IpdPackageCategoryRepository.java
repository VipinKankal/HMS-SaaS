package com.hms.modules.ipdpackage.repository;

import com.hms.modules.ipdpackage.entity.IpdPackageCategory;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IpdPackageCategoryRepository extends JpaRepository<IpdPackageCategory, UUID> {
    @org.springframework.data.jpa.repository.Query("""
            select c from IpdPackageCategory c
            where c.organizationId = :organizationId and c.branchId = :branchId
              and (:status = 'ALL'
                   or (:status = 'ARCHIVED' and c.deletedAt is not null)
                   or (:status <> 'ARCHIVED' and c.deletedAt is null and c.status = :status))
            """)
    Page<IpdPackageCategory> searchByStatus(
            @org.springframework.data.repository.query.Param("organizationId") UUID organizationId,
            @org.springframework.data.repository.query.Param("branchId") UUID branchId,
            @org.springframework.data.repository.query.Param("status") String status,
            Pageable pageable);

    Optional<IpdPackageCategory> findByIdAndOrganizationIdAndBranchIdAndDeletedAtIsNull(
            UUID id, UUID organizationId, UUID branchId);
    Optional<IpdPackageCategory> findByIdAndOrganizationIdAndBranchId(
            UUID id, UUID organizationId, UUID branchId);
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("""
            select c from IpdPackageCategory c
            where c.id = :id and c.organizationId = :organizationId and c.branchId = :branchId
            """)
    Optional<IpdPackageCategory> findForUpdate(
            @org.springframework.data.repository.query.Param("id") UUID id,
            @org.springframework.data.repository.query.Param("organizationId") UUID organizationId,
            @org.springframework.data.repository.query.Param("branchId") UUID branchId);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("""
            select c from IpdPackageCategory c
            where c.organizationId = :organizationId and c.branchId = :branchId
              and lower(c.name) = lower(:name) and c.status = 'ACTIVE' and c.deletedAt is null
            """)
    Optional<IpdPackageCategory> findActiveForUpdate(
            @org.springframework.data.repository.query.Param("organizationId") UUID organizationId,
            @org.springframework.data.repository.query.Param("branchId") UUID branchId,
            @org.springframework.data.repository.query.Param("name") String name);

    Optional<IpdPackageCategory> findByOrganizationIdAndBranchIdAndNameIgnoreCaseAndStatusAndDeletedAtIsNull(
            UUID organizationId, UUID branchId, String name, String status);
    Optional<IpdPackageCategory> findByIdAndOrganizationIdAndBranchIdAndStatusAndDeletedAtIsNull(
            UUID id, UUID organizationId, UUID branchId, String status);

    boolean existsByOrganizationIdAndBranchIdAndNameIgnoreCaseAndDeletedAtIsNull(
            UUID organizationId, UUID branchId, String name);

    boolean existsByOrganizationIdAndBranchIdAndNameIgnoreCaseAndIdNotAndDeletedAtIsNull(
            UUID organizationId, UUID branchId, String name, UUID id);

    @org.springframework.data.jpa.repository.Query(value = """
            select exists (
                select 1
                from ipd_package_versions v
                join ipd_packages p on p.id = v.package_id
                where v.package_category_id = :categoryId
                  and p.organization_id = :organizationId
                  and p.branch_id = :branchId
                  and p.current_version = v.version_number
                  and p.catalog_status = 'ACTIVE'
                  and p.deleted_at is null
            )
            """, nativeQuery = true)
    boolean hasActivePackages(
            @org.springframework.data.repository.query.Param("categoryId") UUID categoryId,
            @org.springframework.data.repository.query.Param("organizationId") UUID organizationId,
            @org.springframework.data.repository.query.Param("branchId") UUID branchId);

    @org.springframework.data.jpa.repository.Query(value = """
            select exists (
                select 1
                from ipd_package_versions v
                join ipd_packages p on p.id = v.package_id
                where v.package_category_id = :categoryId
                  and p.organization_id = :organizationId
                  and p.branch_id = :branchId
                  and p.current_version = v.version_number
            )
            """, nativeQuery = true)
    boolean hasPackages(
            @org.springframework.data.repository.query.Param("categoryId") UUID categoryId,
            @org.springframework.data.repository.query.Param("organizationId") UUID organizationId,
            @org.springframework.data.repository.query.Param("branchId") UUID branchId);

    @org.springframework.data.jpa.repository.Query(value = """
            select exists (
                select 1
                from ipd_package_versions v
                join ipd_packages p on p.id = v.package_id
                where v.package_category_id = :categoryId
                  and p.organization_id = :organizationId
                  and p.branch_id = :branchId
            )
            """, nativeQuery = true)
    boolean hasPackageHistory(
            @org.springframework.data.repository.query.Param("categoryId") UUID categoryId,
            @org.springframework.data.repository.query.Param("organizationId") UUID organizationId,
            @org.springframework.data.repository.query.Param("branchId") UUID branchId);
}
