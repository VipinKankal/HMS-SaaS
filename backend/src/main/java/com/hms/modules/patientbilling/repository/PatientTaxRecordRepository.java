package com.hms.modules.patientbilling.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

import com.hms.modules.patientbilling.entity.PatientTaxRecord;
public interface PatientTaxRecordRepository extends JpaRepository<PatientTaxRecord, UUID> {

    List<PatientTaxRecord> findByPatientBillId(UUID patientBillId);
}