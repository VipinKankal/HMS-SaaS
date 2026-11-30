package com.hms.modules.ipdpackage.repository;
import com.hms.modules.ipdpackage.entity.IpdPackage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;
public interface IpdPackageRepository extends JpaRepository<IpdPackage,UUID> {
    @org.springframework.data.jpa.repository.Query("""
            select p from IpdPackage p
            where p.organizationId = :org and p.branchId = :branch
              and (:status = 'ALL'
                   or (:status = 'ARCHIVED' and p.deletedAt is not null)
                   or (:status <> 'ARCHIVED' and p.deletedAt is null and p.catalogStatus = :status))
            """)
    Page<IpdPackage> searchByStatus(@org.springframework.data.repository.query.Param("org") UUID org,
            @org.springframework.data.repository.query.Param("branch") UUID branch,
            @org.springframework.data.repository.query.Param("status") String status, Pageable page);
    Optional<IpdPackage> findByIdAndOrganizationIdAndBranchId(UUID id, UUID org, UUID branch);
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select p from IpdPackage p where p.id = :id and p.organizationId = :org and p.branchId = :branch")
    Optional<IpdPackage> findForUpdate(@org.springframework.data.repository.query.Param("id") UUID id,
            @org.springframework.data.repository.query.Param("org") UUID org,
            @org.springframework.data.repository.query.Param("branch") UUID branch);
    boolean existsByBranchIdAndCodeIgnoreCase(UUID branch, String code);
}
