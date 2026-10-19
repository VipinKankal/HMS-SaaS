package com.hms.radiology.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

import com.hms.radiology.entity.RadiologyProcedure;
public interface RadiologyProcedureRepository extends JpaRepository<RadiologyProcedure, UUID> {

    Page<RadiologyProcedure> findByStatus(String status, Pageable pageable);

    boolean existsByOrganizationIdAndCodeIgnoreCase(UUID organizationId, String code);

    boolean existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(UUID organizationId, String code, UUID id);

    @org.springframework.data.jpa.repository.Query("""
            select p from RadiologyProcedure p
            where p.organizationId = :org
              and (:status is null or p.status = :status)
              and (:search is null or lower(p.name) like lower(concat('%', :search, '%'))
                   or lower(p.code) like lower(concat('%', :search, '%')))
            order by p.name
            """)
    java.util.List<RadiologyProcedure> listForOwner(
            @org.springframework.data.repository.query.Param("org") UUID org,
            @org.springframework.data.repository.query.Param("status") String status,
            @org.springframework.data.repository.query.Param("search") String search);
}