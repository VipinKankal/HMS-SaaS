package com.hms.modules.patientbilling.repository;

import com.hms.modules.patientbilling.entity.PatientRefundReceipt;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PatientRefundReceiptRepository extends JpaRepository<PatientRefundReceipt, UUID> {

    Optional<PatientRefundReceipt> findByPatientRefundId(UUID patientRefundId);
}
