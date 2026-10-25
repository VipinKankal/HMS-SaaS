package com.hms.modules.patientbilling.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

import com.hms.modules.patientbilling.entity.PatientCharge;
public interface PatientChargeRepository extends JpaRepository<PatientCharge, UUID> {

    @Query("""
            select c from PatientCharge c
            where (:patientId is null or c.patientId = :patientId)
              and (:status is null or c.status = :status)
              and c.branchId = :branchId
            """)
    Page<PatientCharge> search(@Param("patientId") UUID patientId,
                               @Param("status") String status,
                               @Param("branchId") UUID branchId,
                               Pageable pageable);

    List<PatientCharge> findByIdIn(List<UUID> ids);

    boolean existsByLaboratoryOrderItemId(UUID laboratoryOrderItemId);

    PatientCharge findByLaboratoryOrderItemId(UUID laboratoryOrderItemId);
}