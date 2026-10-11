package com.hms.patientbilling;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface PatientChargeRepository extends JpaRepository<PatientCharge, UUID> {
}