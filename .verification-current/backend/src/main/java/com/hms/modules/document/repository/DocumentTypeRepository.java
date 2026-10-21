package com.hms.modules.document.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.document.entity.DocumentType;
public interface DocumentTypeRepository extends JpaRepository<DocumentType, UUID> {

    Optional<DocumentType> findByIdAndOrganizationId(UUID id, UUID organizationId);

    List<DocumentType> findByOrganizationIdAndStatusOrderByNameAsc(UUID organizationId, String status);
}
