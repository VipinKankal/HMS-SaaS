package com.hms.modules.patient.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

import com.hms.modules.patient.entity.PatientConsent;
public interface PatientConsentRepository extends JpaRepository<PatientConsent, UUID> {

    Page<PatientConsent> findByPatientId(UUID patientId, Pageable pageable);

    Optional<PatientConsent> findByIdAndPatientId(UUID id, UUID patientId);
}
