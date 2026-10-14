package com.hms.patientbilling.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

import com.hms.patientbilling.entity.PatientBillItem;
public interface PatientBillItemRepository extends JpaRepository<PatientBillItem, UUID> {

    List<PatientBillItem> findByPatientBillId(UUID patientBillId);
}