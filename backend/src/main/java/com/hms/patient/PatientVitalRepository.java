package com.hms.patient;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface PatientVitalRepository extends JpaRepository<PatientVital, UUID> {
}