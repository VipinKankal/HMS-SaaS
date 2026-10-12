package com.hms.patientbilling;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PatientBillItemRepository extends JpaRepository<PatientBillItem, UUID> {

    List<PatientBillItem> findByPatientBillId(UUID patientBillId);
}