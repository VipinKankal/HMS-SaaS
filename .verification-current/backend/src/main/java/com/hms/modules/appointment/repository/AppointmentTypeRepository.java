package com.hms.modules.appointment.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

import com.hms.modules.appointment.entity.AppointmentType;
public interface AppointmentTypeRepository extends JpaRepository<AppointmentType, UUID> {

    @Query("select (count(t) > 0) from AppointmentType t where t.id = :id and t.organizationId = :org and (t.branchId is null or t.branchId = :branch)")
    boolean existsAvailable(@Param("id") UUID id, @Param("org") UUID org, @Param("branch") UUID branch);

    @org.springframework.data.jpa.repository.Query("select t from AppointmentType t where t.organizationId=:org and (t.branchId is null or t.branchId=:branch) and (:status is null or t.status=:status)")
    org.springframework.data.domain.Page<AppointmentType> search(@org.springframework.data.repository.query.Param("org") UUID org,
            @org.springframework.data.repository.query.Param("branch") UUID branch,
            @org.springframework.data.repository.query.Param("status") String status, org.springframework.data.domain.Pageable pageable);

    Page<AppointmentType> findByStatus(String status, Pageable pageable);
}
