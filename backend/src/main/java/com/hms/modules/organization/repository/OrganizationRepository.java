package com.hms.modules.organization.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.organization.entity.Organization;
public interface OrganizationRepository extends JpaRepository<Organization, UUID> {

    List<Organization> findByCompanyIdOrderByNameAsc(UUID companyId);

    Page<Organization> findByCompanyId(UUID companyId, Pageable pageable);

    List<Organization> findByStatusOrderByNameAsc(String status);

    Page<Organization> findByStatus(String status, Pageable pageable);

    Page<Organization> findByCompanyIdAndStatus(UUID companyId, String status, Pageable pageable);

    Optional<Organization> findByIdAndCompanyId(UUID id, UUID companyId);

    Optional<Organization> findByCompanyIdAndCode(UUID companyId, String code);

    boolean existsByCompanyIdAndCode(UUID companyId, String code);
    boolean existsByCompanyIdAndEmailIgnoreCase(UUID companyId, String email);

    boolean existsBySlug(String slug);
    Optional<Organization> findBySlugAndStatus(String slug, String status);
}
