package com.hms.modules.patientbilling.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.patientbilling.entity.PatientPaymentTransaction;
public interface PatientPaymentTransactionRepository extends JpaRepository<PatientPaymentTransaction, UUID> {

    List<PatientPaymentTransaction> findByPatientPaymentId(UUID patientPaymentId);

    Optional<PatientPaymentTransaction> findByTransactionReference(String transactionReference);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select t from PatientPaymentTransaction t where t.transactionReference = :reference")
    Optional<PatientPaymentTransaction> findByReferenceForUpdate(@org.springframework.data.repository.query.Param("reference") String reference);
}
