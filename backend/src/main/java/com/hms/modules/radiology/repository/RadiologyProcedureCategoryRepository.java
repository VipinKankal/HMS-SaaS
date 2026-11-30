package com.hms.modules.radiology.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

import com.hms.modules.radiology.entity.RadiologyProcedureCategory;
public interface RadiologyProcedureCategoryRepository extends JpaRepository<RadiologyProcedureCategory, UUID> {

    @org.springframework.data.jpa.repository.Query("""
            select c from RadiologyProcedureCategory c where c.organizationId = :org
              and (:status = 'ALL'
                   or (:status = 'ARCHIVED' and c.deletedAt is not null)
                   or (:status <> 'ARCHIVED' and c.deletedAt is null and c.status = :status))
            """)
    Page<RadiologyProcedureCategory> searchByStatus(
            @org.springframework.data.repository.query.Param("org") UUID organizationId,
            @org.springframework.data.repository.query.Param("status") String status,
            Pageable pageable);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select c from RadiologyProcedureCategory c where c.id = :id")
    java.util.Optional<RadiologyProcedureCategory> findForUpdate(
            @org.springframework.data.repository.query.Param("id") UUID id);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("""
            select c from RadiologyProcedureCategory c
            where c.id = :id and c.organizationId = :organizationId
            """)
    java.util.Optional<RadiologyProcedureCategory> findForUpdateByIdAndOrganizationId(
            @org.springframework.data.repository.query.Param("id") UUID id,
            @org.springframework.data.repository.query.Param("organizationId") UUID organizationId);

    boolean existsByOrganizationIdAndCodeIgnoreCase(UUID organizationId, String code);

    boolean existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(UUID organizationId, String code, UUID id);
}