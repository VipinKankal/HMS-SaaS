package com.hms.modules.report.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.report.entity.ReportExport;
public interface ReportExportRepository extends JpaRepository<ReportExport, UUID> {

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.QueryHints(@jakarta.persistence.QueryHint(name = "jakarta.persistence.lock.timeout", value = "-2"))
    List<ReportExport> findByStatusOrderByCreatedAtAsc(String status, Pageable pageable);

    @org.springframework.data.jpa.repository.Query("select r from ReportExport r where r.organizationId = :organizationId and (r.branchId is null or r.branchId = :branchId)")
    Page<ReportExport> findAccessible(
            @org.springframework.data.repository.query.Param("organizationId") UUID organizationId,
            @org.springframework.data.repository.query.Param("branchId") UUID branchId, Pageable pageable);

    Page<ReportExport> findByOrganizationId(UUID organizationId, Pageable pageable);

    Optional<ReportExport> findByIdAndOrganizationId(UUID id, UUID organizationId);
}
