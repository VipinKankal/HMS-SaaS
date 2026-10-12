package com.hms.patientbilling;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PatientTaxRecordRepository extends JpaRepository<PatientTaxRecord, UUID> {

    List<PatientTaxRecord> findByPatientBillId(UUID patientBillId);
}