package com.hms.modules.opd.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

import com.hms.modules.opd.entity.VisitType;
public interface VisitTypeRepository extends JpaRepository<VisitType, UUID> {

    @org.springframework.data.jpa.repository.Query("select t from VisitType t where t.organizationId=:org and (:status is null or t.status=:status)")
    org.springframework.data.domain.Page<VisitType> search(@org.springframework.data.repository.query.Param("org") UUID org,
            @org.springframework.data.repository.query.Param("status") String status, org.springframework.data.domain.Pageable pageable);

    Page<VisitType> findByStatus(String status, Pageable pageable);
}
