package com.hms.modules.patientbilling.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

import com.hms.modules.patientbilling.entity.PatientAdjustment;
public interface PatientAdjustmentRepository extends JpaRepository<PatientAdjustment, UUID> {
}