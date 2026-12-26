package com.hms.modules.document.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.document.entity.Document;
public interface DocumentRepository extends JpaRepository<Document, UUID> {

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select d from Document d where d.id = :id and d.organizationId = :organizationId")
    Optional<Document> findForUpdate(
            @org.springframework.data.repository.query.Param("id") UUID id,
            @org.springframework.data.repository.query.Param("organizationId") UUID organizationId);

    @org.springframework.data.jpa.repository.Query("select d from Document d where d.organizationId = :organizationId and (d.branchId is null or d.branchId = :branchId)")
    Page<Document> findAccessible(
            @org.springframework.data.repository.query.Param("organizationId") UUID organizationId,
            @org.springframework.data.repository.query.Param("branchId") UUID branchId, Pageable pageable);

    @org.springframework.data.jpa.repository.Query("""
            select d from Document d
            where d.organizationId = :organizationId
              and (d.branchId is null or d.branchId = :branchId)
              and (d.entityType is null or upper(d.entityType) <> 'PATIENT_ID_PROOF')
            """)
    Page<Document> findAccessibleExcludingPatientIdProof(
            @org.springframework.data.repository.query.Param("organizationId") UUID organizationId,
            @org.springframework.data.repository.query.Param("branchId") UUID branchId, Pageable pageable);

    List<Document> findByEntityTypeAndEntityIdAndOrganizationIdOrderByCreatedAtDesc(String entityType, UUID entityId, UUID organizationId);

    Optional<Document> findByIdAndOrganizationId(UUID id, UUID organizationId);

    Page<Document> findByOrganizationId(UUID organizationId, Pageable pageable);

    List<Document> findByPatientIdAndOrganizationIdOrderByCreatedAtDesc(UUID patientId, UUID organizationId);

    List<Document> findByPatientIdAndOrganizationIdAndBranchIdOrderByCreatedAtDesc(UUID patientId, UUID organizationId, UUID branchId);

    List<Document> findByEntityTypeAndEntityIdOrderByCreatedAtDesc(String entityType, UUID entityId);
}
