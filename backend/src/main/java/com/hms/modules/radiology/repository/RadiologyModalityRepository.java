package com.hms.modules.radiology.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

import com.hms.modules.radiology.entity.RadiologyModality;
public interface RadiologyModalityRepository extends JpaRepository<RadiologyModality, UUID> {

    @org.springframework.data.jpa.repository.Query("""
            select m from RadiologyModality m
            where (:organizationId is null or m.organizationId = :organizationId)
              and (:branchId is null or m.branchId = :branchId)
              and (:status = 'ALL'
                   or (:status = 'ARCHIVED' and m.deletedAt is not null)
                   or (:status <> 'ARCHIVED' and m.deletedAt is null and m.status = :status))
            """)
    Page<RadiologyModality> searchByStatus(
            @org.springframework.data.repository.query.Param("organizationId") UUID organizationId,
            @org.springframework.data.repository.query.Param("branchId") UUID branchId,
            @org.springframework.data.repository.query.Param("status") String status,
            Pageable pageable);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select m from RadiologyModality m where m.id = :id")
    java.util.Optional<RadiologyModality> findForUpdate(@org.springframework.data.repository.query.Param("id") UUID id);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("""
            select m from RadiologyModality m
            where m.id = :id and m.organizationId = :organizationId
            """)
    java.util.Optional<RadiologyModality> findForUpdateByIdAndOrganizationId(
            @org.springframework.data.repository.query.Param("id") UUID id,
            @org.springframework.data.repository.query.Param("organizationId") UUID organizationId);

    boolean existsByOrganizationIdAndCodeIgnoreCase(UUID organizationId, String code);

    boolean existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(UUID organizationId, String code, UUID id);

    Page<RadiologyModality> findByOrganizationIdAndBranchIdAndStatus(UUID organizationId, UUID branchId, String status, Pageable pageable);

    boolean existsByOrganizationIdAndBranchIdAndNameIgnoreCase(UUID organizationId, UUID branchId, String name);

    boolean existsByOrganizationIdAndBranchIdAndCodeIgnoreCase(UUID organizationId, UUID branchId, String code);

    boolean existsByOrganizationIdAndBranchIdAndCodeIgnoreCaseAndIdNot(UUID organizationId, UUID branchId, String code, UUID id);
}
