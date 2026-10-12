package com.hms.patient;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PatientConsentRepository extends JpaRepository<PatientConsent, UUID> {

    Page<PatientConsent> findByPatientId(UUID patientId, Pageable pageable);

    Optional<PatientConsent> findByIdAndPatientId(UUID id, UUID patientId);
}
