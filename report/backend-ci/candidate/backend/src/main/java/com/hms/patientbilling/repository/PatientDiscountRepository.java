package com.hms.modules.patientbilling.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

import com.hms.modules.patientbilling.entity.PatientDiscount;
public interface PatientDiscountRepository extends JpaRepository<PatientDiscount, UUID> {

    List<PatientDiscount> findByPatientBillId(UUID patientBillId);
}