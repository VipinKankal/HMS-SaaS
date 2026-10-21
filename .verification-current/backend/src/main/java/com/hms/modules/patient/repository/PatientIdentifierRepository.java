package com.hms.modules.patient.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

import com.hms.modules.patient.entity.PatientIdentifier;
public interface PatientIdentifierRepository extends JpaRepository<PatientIdentifier, UUID> {

    Page<PatientIdentifier> findByPatientId(UUID patientId, Pageable pageable);

    Optional<PatientIdentifier> findByIdAndPatientId(UUID id, UUID patientId);
}
