package com.hms.patientbilling;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

import com.hms.patientbilling.entity.PatientAdjustment;
public interface PatientAdjustmentRepository extends JpaRepository<PatientAdjustment, UUID> {
}