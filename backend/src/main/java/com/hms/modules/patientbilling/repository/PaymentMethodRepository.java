package com.hms.modules.patientbilling.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

import com.hms.modules.patientbilling.entity.PaymentMethod;
public interface PaymentMethodRepository extends JpaRepository<PaymentMethod, UUID> {

    Page<PaymentMethod> findByOrganizationId(UUID organizationId, Pageable pageable);

    Page<PaymentMethod> findByOrganizationIdAndStatus(
            UUID organizationId, String status, Pageable pageable);

    java.util.Optional<PaymentMethod> findByIdAndOrganizationId(UUID id, UUID organizationId);

    Page<PaymentMethod> findByStatus(String status, Pageable pageable);

    boolean existsByOrganizationIdAndCodeIgnoreCase(UUID organizationId, String code);

    boolean existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(UUID organizationId, String code, UUID id);
}