package com.hms.patientportal;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface PatientPortalSessionRepository extends JpaRepository<PatientPortalSession, UUID> {
}