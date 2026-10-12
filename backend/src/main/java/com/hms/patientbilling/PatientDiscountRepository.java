package com.hms.patientbilling;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PatientDiscountRepository extends JpaRepository<PatientDiscount, UUID> {

    List<PatientDiscount> findByPatientBillId(UUID patientBillId);
}