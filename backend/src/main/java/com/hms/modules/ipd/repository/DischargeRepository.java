package com.hms.modules.ipd.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

import com.hms.modules.ipd.entity.Discharge;
public interface DischargeRepository extends JpaRepository<Discharge, UUID> {

    Optional<Discharge> findFirstByAdmissionIdOrderByCreatedAtDesc(UUID admissionId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select d from Discharge d
            where d.admissionId = :admissionId and d.status in ('DRAFT', 'FINALIZED')
            order by d.createdAt desc
            """)
    Optional<Discharge> findActiveWorkflowForUpdate(@Param("admissionId") UUID admissionId);

    boolean existsByAdmissionId(UUID admissionId);

    boolean existsByAdmissionIdAndStatus(UUID admissionId, String status);
}
