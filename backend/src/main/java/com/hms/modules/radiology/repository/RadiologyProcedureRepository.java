package com.hms.modules.radiology.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

import com.hms.modules.radiology.entity.RadiologyProcedure;
public interface RadiologyProcedureRepository extends JpaRepository<RadiologyProcedure, UUID> {

    Page<RadiologyProcedure> findByStatus(String status, Pageable pageable);
    @org.springframework.data.jpa.repository.Query("select t from RadiologyProcedure t where t.organizationId=:organizationId and t.deletedAt is null")
    Page<RadiologyProcedure> findByOrganizationId(@org.springframework.data.repository.query.Param("organizationId") UUID organizationId, Pageable pageable);
    @org.springframework.data.jpa.repository.Query("select t from RadiologyProcedure t where t.organizationId=:organizationId and t.status=:status and t.deletedAt is null")
    Page<RadiologyProcedure> findByOrganizationIdAndStatus(@org.springframework.data.repository.query.Param("organizationId") UUID organizationId,
            @org.springframework.data.repository.query.Param("status") String status, Pageable pageable);
    @org.springframework.data.jpa.repository.Query("select t from RadiologyProcedure t where t.organizationId=:org and t.deletedAt is null and (t.branchId=:branch or t.branchId is null) and (:status is null or t.status=:status)")
    Page<RadiologyProcedure> findForBranch(@org.springframework.data.repository.query.Param("org") UUID org,
            @org.springframework.data.repository.query.Param("branch") UUID branch,
            @org.springframework.data.repository.query.Param("status") String status, Pageable pageable);

    boolean existsByOrganizationIdAndCodeIgnoreCase(UUID organizationId, String code);

    boolean existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(UUID organizationId, String code, UUID id);

    @org.springframework.data.jpa.repository.Query("""
            select p from RadiologyProcedure p
            where p.organizationId = :org
              and p.deletedAt is null
              and (:status is null or p.status = :status)
              and (cast(:search as string) is null
                   or lower(p.name) like lower(concat('%', cast(:search as string), '%'))
                   or lower(p.code) like lower(concat('%', cast(:search as string), '%')))
            order by p.name
            """)
    java.util.List<RadiologyProcedure> listForOwner(
            @org.springframework.data.repository.query.Param("org") UUID org,
            @org.springframework.data.repository.query.Param("status") String status,
            @org.springframework.data.repository.query.Param("search") String search);
}
