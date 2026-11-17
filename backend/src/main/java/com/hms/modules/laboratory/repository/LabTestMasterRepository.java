package com.hms.modules.laboratory.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

import com.hms.modules.laboratory.entity.LabTestMaster;
public interface LabTestMasterRepository extends JpaRepository<LabTestMaster, UUID> {

    @org.springframework.data.jpa.repository.Query("select t from LabTestMaster t where t.organizationId=:organizationId and t.deletedAt is null")
    Page<LabTestMaster> findByOrganizationId(@org.springframework.data.repository.query.Param("organizationId") UUID organizationId, Pageable pageable);
    @org.springframework.data.jpa.repository.Query("select t from LabTestMaster t where t.organizationId=:organizationId and t.status=:status and t.deletedAt is null")
    Page<LabTestMaster> findByOrganizationIdAndStatus(@org.springframework.data.repository.query.Param("organizationId") UUID organizationId,
            @org.springframework.data.repository.query.Param("status") String status, Pageable pageable);
    @org.springframework.data.jpa.repository.Query("select t from LabTestMaster t where t.organizationId=:org and t.deletedAt is null and (t.branchId=:branch or t.branchId is null) and (:status is null or t.status=:status)")
    Page<LabTestMaster> findForBranch(@org.springframework.data.repository.query.Param("org") UUID org,
            @org.springframework.data.repository.query.Param("branch") UUID branch,
            @org.springframework.data.repository.query.Param("status") String status, Pageable pageable);

    Page<LabTestMaster> findByStatus(String status, Pageable pageable);

    boolean existsByOrganizationIdAndCodeIgnoreCase(UUID organizationId, String code);

    boolean existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(UUID organizationId, String code, UUID id);

    @org.springframework.data.jpa.repository.Query("""
            select t from LabTestMaster t
            where t.organizationId = :org
              and t.deletedAt is null
              and (:status is null or t.status = :status)
              and (cast(:search as string) is null
                   or lower(t.name) like lower(concat('%', cast(:search as string), '%'))
                   or lower(t.code) like lower(concat('%', cast(:search as string), '%')))
            order by t.name
            """)
    java.util.List<LabTestMaster> listForOwner(
            @org.springframework.data.repository.query.Param("org") UUID org,
            @org.springframework.data.repository.query.Param("status") String status,
            @org.springframework.data.repository.query.Param("search") String search);
}
