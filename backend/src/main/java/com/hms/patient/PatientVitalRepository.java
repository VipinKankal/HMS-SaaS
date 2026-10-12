package com.hms.patient;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PatientVitalRepository extends JpaRepository<PatientVital, UUID> {

    Page<PatientVital> findByPatientId(UUID patientId, Pageable pageable);

    Optional<PatientVital> findByIdAndPatientId(UUID id, UUID patientId);
}
