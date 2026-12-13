package com.hms.modules.patientbilling.repository;



import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

import com.hms.modules.patientbilling.entity.PatientReceipt;
public interface PatientReceiptRepository extends JpaRepository<PatientReceipt, UUID> {

    List<PatientReceipt> findByPatientPaymentId(UUID patientPaymentId);

    @Query("""
            select r from PatientReceipt r
            join PatientPayment p on r.patientPaymentId = p.id
            join PatientBill b on p.patientBillId = b.id
            where (:patientId is null or p.patientId = :patientId)
              and b.organizationId = :organizationId
              and b.branchId = :branchId
            """)
    Page<PatientReceipt> search(@Param("patientId") UUID patientId,
                                @Param("organizationId") UUID organizationId,
                                @Param("branchId") UUID branchId,
                                Pageable pageable);
}