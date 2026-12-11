package com.hms.modules.patientbilling.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;
import java.util.Optional;

import com.hms.modules.patientbilling.entity.RefundMethod;
public interface RefundMethodRepository extends JpaRepository<RefundMethod, UUID> {

    Page<RefundMethod> findByStatus(String status, Pageable pageable);

    Page<RefundMethod> findByOrganizationId(UUID organizationId, Pageable pageable);

    Page<RefundMethod> findByOrganizationIdAndStatus(UUID organizationId, String status, Pageable pageable);

    Optional<RefundMethod> findByIdAndOrganizationId(UUID id, UUID organizationId);

    boolean existsByOrganizationIdAndCodeIgnoreCase(UUID organizationId, String code);

    boolean existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(UUID organizationId, String code, UUID id);
}