package com.hms.patientportal;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface PatientPortalCredentialRepository extends JpaRepository<PatientPortalCredential, UUID> {
}