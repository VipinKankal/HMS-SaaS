package com.hms.modules.laboratory.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.laboratory.entity.LabOrder;
public interface LabOrderRepository extends JpaRepository<LabOrder, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from LabOrder o where o.id = :id")
    Optional<LabOrder> findForUpdate(@Param("id") UUID id);

    org.springframework.data.domain.Page<LabOrder> findByPatientIdAndOrganizationIdOrderByCreatedAtDesc(UUID patientId, UUID organizationId, org.springframework.data.domain.Pageable pageable);

    @Query("""
            select o from LabOrder o
            where (:patientId is null or o.patientId = :patientId)
              and (:status is null or o.status = :status)
              and o.branchId = :branchId
            """)
    Page<LabOrder> search(@Param("patientId") UUID patientId,
                          @Param("status") String status,
                          @Param("branchId") UUID branchId,
                          Pageable pageable);

    Page<LabOrder> findByPatientIdOrderByCreatedAtDesc(UUID patientId, Pageable pageable);
}
