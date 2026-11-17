package com.hms.modules.ipdpackage.repository;
import com.hms.modules.ipdpackage.entity.IpdPackage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;
public interface IpdPackageRepository extends JpaRepository<IpdPackage,UUID> {
    @org.springframework.data.jpa.repository.Query("select p from IpdPackage p where p.organizationId=:org and p.branchId=:branch and p.deletedAt is null")
    Page<IpdPackage> findByOrganizationIdAndBranchId(@org.springframework.data.repository.query.Param("org") UUID org,
            @org.springframework.data.repository.query.Param("branch") UUID branch, Pageable page);
    Optional<IpdPackage> findByIdAndOrganizationIdAndBranchId(UUID id, UUID org, UUID branch);
    boolean existsByBranchIdAndCodeIgnoreCase(UUID branch, String code);
}
