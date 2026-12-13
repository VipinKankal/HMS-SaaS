package com.hms.modules.patientbilling.repository;



import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

import com.hms.modules.patientbilling.entity.PatientRefund;
public interface PatientRefundRepository extends JpaRepository<PatientRefund, UUID> {

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from PatientRefund r where r.id = :id")
    java.util.Optional<PatientRefund> findForUpdate(@Param("id") UUID id);

    List<PatientRefund> findByPatientPaymentId(UUID patientPaymentId);

    @Query("""
            select r from PatientRefund r
            join PatientPayment p on r.patientPaymentId = p.id
            join PatientBill b on p.patientBillId = b.id
            where (:patientId is null or p.patientId = :patientId)
              and (:status is null or r.status = :status)
              and b.organizationId = :organizationId
              and b.branchId = :branchId
              and ((:includeConsultation = true and b.appointmentId is not null)
                or (:includeNonConsultation = true and b.appointmentId is null))
            """)
    Page<PatientRefund> search(@Param("patientId") UUID patientId,
                               @Param("status") String status,
                               @Param("organizationId") UUID organizationId,
                               @Param("branchId") UUID branchId,
                               @Param("includeConsultation") boolean includeConsultation,
                               @Param("includeNonConsultation") boolean includeNonConsultation,
                               Pageable pageable);

    @Query("""
            select coalesce(sum(r.amount), 0) from PatientRefund r
            join PatientPayment p on r.patientPaymentId = p.id
            where p.patientBillId = :billId
              and r.status in :statuses
            """)
    java.math.BigDecimal sumCommittedByBillId(@Param("billId") UUID billId,
                                              @Param("statuses") java.util.Collection<String> statuses);
}
