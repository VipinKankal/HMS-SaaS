package com.hms.modules.branch.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.branch.entity.Branch;
public interface BranchRepository extends JpaRepository<Branch, UUID> {

    org.springframework.data.domain.Page<Branch> findByOrganizationCompanyId(UUID companyId, org.springframework.data.domain.Pageable pageable);

    List<Branch> findByOrganizationIdOrderByNameAsc(UUID organizationId);

    List<Branch> findByOrganizationIdAndStatusOrderByNameAsc(UUID organizationId, String status);

    Page<Branch> findByOrganizationId(UUID organizationId, Pageable pageable);

    Page<Branch> findByStatus(String status, Pageable pageable);

    Page<Branch> findByOrganizationIdAndStatus(UUID organizationId, String status, Pageable pageable);

    Optional<Branch> findByIdAndOrganizationId(UUID id, UUID organizationId);

    Optional<Branch> findByOrganizationIdAndCode(UUID organizationId, String code);

    boolean existsByOrganizationIdAndCode(UUID organizationId, String code);
}
