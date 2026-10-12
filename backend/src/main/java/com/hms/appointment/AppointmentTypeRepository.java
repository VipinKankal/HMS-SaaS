package com.hms.appointment;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface AppointmentTypeRepository extends JpaRepository<AppointmentType, UUID> {

    @org.springframework.data.jpa.repository.Query("select t from AppointmentType t where t.organizationId=:org and (t.branchId is null or t.branchId=:branch) and (:status is null or t.status=:status)")
    org.springframework.data.domain.Page<AppointmentType> search(@org.springframework.data.repository.query.Param("org") UUID org,
            @org.springframework.data.repository.query.Param("branch") UUID branch,
            @org.springframework.data.repository.query.Param("status") String status, org.springframework.data.domain.Pageable pageable);

    Page<AppointmentType> findByStatus(String status, Pageable pageable);
}
