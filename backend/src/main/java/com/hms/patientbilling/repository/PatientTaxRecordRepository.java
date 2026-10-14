package com.hms.patientbilling.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

import com.hms.patientbilling.entity.PatientTaxRecord;
public interface PatientTaxRecordRepository extends JpaRepository<PatientTaxRecord, UUID> {

    List<PatientTaxRecord> findByPatientBillId(UUID patientBillId);
}