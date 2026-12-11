package com.hms.modules.patientbilling.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

import com.hms.modules.patientbilling.entity.PatientBill;
public interface PatientBillRepository extends JpaRepository<PatientBill, UUID> {

    java.util.Optional<PatientBill> findByIdAndOrganizationId(UUID id, UUID organizationId);

    java.util.Optional<PatientBill> findByIdAndOrganizationIdAndBranchId(
            UUID id, UUID organizationId, UUID branchId);

    java.util.Optional<PatientBill> findByAppointmentId(UUID appointmentId);

    org.springframework.data.domain.Page<PatientBill> findByPatientIdAndOrganizationIdOrderByCreatedAtDesc(UUID patientId, UUID organizationId, org.springframework.data.domain.Pageable pageable);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from PatientBill b where b.id = :id")
    java.util.Optional<PatientBill> findForUpdate(@Param("id") UUID id);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from PatientBill b where b.appointmentId = :appointmentId")
    java.util.Optional<PatientBill> findByAppointmentIdForUpdate(@Param("appointmentId") UUID appointmentId);

    @Query("""
            select b from PatientBill b
            where (:patientId is null or b.patientId = :patientId)
              and (:status is null or b.status = :status)
              and b.branchId = :branchId
            """)
    Page<PatientBill> search(@Param("patientId") UUID patientId,
                             @Param("status") String status,
                             @Param("branchId") UUID branchId,
                             Pageable pageable);

    @Query("""
            select b from PatientBill b
            where (:patientId is null or b.patientId = :patientId)
              and (:status is null or b.status = :status)
              and b.organizationId = :organizationId
              and b.branchId = :branchId
            """)
    Page<PatientBill> searchForTenant(@Param("organizationId") UUID organizationId,
                                     @Param("patientId") UUID patientId,
                                     @Param("status") String status,
                                     @Param("branchId") UUID branchId,
                                     Pageable pageable);

    Page<PatientBill> findByPatientIdOrderByCreatedAtDesc(UUID patientId, Pageable pageable);
}
