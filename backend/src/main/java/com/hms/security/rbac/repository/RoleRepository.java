package com.hms.security.rbac.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.security.rbac.entity.Role;
public interface RoleRepository extends JpaRepository<Role, UUID> {

    List<Role> findByIdIn(Collection<UUID> ids);

    Optional<Role> findByCode(String code);

    Optional<Role> findFirstByOrganizationIdAndCode(UUID organizationId, String code);

    Optional<Role> findFirstByOrganizationIdIsNullAndCode(String code);

    Optional<Role> findByCompanyIdAndOrganizationIdIsNullAndCode(UUID companyId, String code);

    List<Role> findByOrganizationIdOrderByNameAsc(UUID organizationId);

    List<Role> findByOrganizationIdIsNullOrderByNameAsc();

    boolean existsByOrganizationIdAndCode(UUID organizationId, String code);

    boolean existsByOrganizationIdIsNullAndCode(String code);

    Page<Role> findByStatus(String status, Pageable pageable);

    Page<Role> findByOrganizationId(UUID organizationId, Pageable pageable);

    Page<Role> findByOrganizationIdAndStatus(UUID organizationId, String status, Pageable pageable);
}
