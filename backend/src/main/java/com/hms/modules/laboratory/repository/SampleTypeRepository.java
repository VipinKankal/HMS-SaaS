package com.hms.modules.laboratory.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

import com.hms.modules.laboratory.entity.SampleType;
public interface SampleTypeRepository extends JpaRepository<SampleType, UUID> {

    @org.springframework.data.jpa.repository.Query("""
            select s from SampleType s
            where s.organizationId = :organizationId
              and (:status = 'ALL'
                   or (:status = 'ARCHIVED' and s.deletedAt is not null)
                   or (:status <> 'ARCHIVED' and s.deletedAt is null and s.status = :status))
            """)
    Page<SampleType> searchByStatus(
            @org.springframework.data.repository.query.Param("organizationId") UUID organizationId,
            @org.springframework.data.repository.query.Param("status") String status,
            Pageable pageable);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select s from SampleType s where s.id = :id")
    java.util.Optional<SampleType> findForUpdate(@org.springframework.data.repository.query.Param("id") UUID id);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("""
            select s from SampleType s
            where s.id = :id and s.organizationId = :organizationId
            """)
    java.util.Optional<SampleType> findForUpdateByIdAndOrganizationId(
            @org.springframework.data.repository.query.Param("id") UUID id,
            @org.springframework.data.repository.query.Param("organizationId") UUID organizationId);

    Page<SampleType> findByStatus(String status, Pageable pageable);

    boolean existsByOrganizationIdAndCodeIgnoreCase(UUID organizationId, String code);

    boolean existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(UUID organizationId, String code, UUID id);
}
