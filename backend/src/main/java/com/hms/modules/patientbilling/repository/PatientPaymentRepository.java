package com.hms.modules.patientbilling.repository;


import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

import com.hms.modules.patientbilling.entity.PatientPayment;
public interface PatientPaymentRepository extends JpaRepository<PatientPayment, UUID> {

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PatientPayment p where p.id = :id")
    java.util.Optional<PatientPayment> findForUpdate(@Param("id") UUID id);

    List<PatientPayment> findByPatientBillId(UUID patientBillId);

    java.util.Optional<PatientPayment> findFirstByPatientPaymentCollectionIdAndStatusInOrderByPaidAtAscCreatedAtAsc(
            UUID patientPaymentCollectionId, List<String> statuses);

    @Query("""
            select p from PatientPayment p
            join PatientBill b on p.patientBillId = b.id
            where (:patientId is null or p.patientId = :patientId)
              and (:status is null or p.status = :status)
              and b.branchId = :branchId
            """)
    Page<PatientPayment> search(@Param("patientId") UUID patientId,
                                @Param("status") String status,
                                @Param("branchId") UUID branchId,
                                Pageable pageable);
}
