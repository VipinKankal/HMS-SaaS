package com.hms.modules.ipdpackage.repository;
import com.hms.modules.ipdpackage.entity.IpdPackage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;
public interface IpdPackageRepository extends JpaRepository<IpdPackage,UUID> {
    Page<IpdPackage> findByOrganizationIdAndBranchId(UUID org, UUID branch, Pageable page);
    Optional<IpdPackage> findByIdAndOrganizationIdAndBranchId(UUID id, UUID org, UUID branch);
    boolean existsByBranchIdAndCodeIgnoreCase(UUID branch, String code);
}
