package com.hms.modules.ipd.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;
import java.util.Optional;
import java.util.Collection;
import java.util.List;

import com.hms.modules.ipd.entity.AdmissionType;
public interface AdmissionTypeRepository extends JpaRepository<AdmissionType, UUID> {

    Page<AdmissionType> findByOrganizationId(UUID organizationId, Pageable pageable);

    Page<AdmissionType> findByOrganizationIdAndStatus(UUID organizationId, String status, Pageable pageable);

    Optional<AdmissionType> findByIdAndOrganizationId(UUID id, UUID organizationId);

    List<AdmissionType> findByIdInAndOrganizationId(Collection<UUID> ids, UUID organizationId);

    boolean existsByIdAndOrganizationId(UUID id, UUID organizationId);

    boolean existsByIdAndOrganizationIdAndStatus(UUID id, UUID organizationId, String status);

    boolean existsByOrganizationIdAndCodeIgnoreCase(UUID organizationId, String code);

    boolean existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(UUID organizationId, String code, UUID id);
}
