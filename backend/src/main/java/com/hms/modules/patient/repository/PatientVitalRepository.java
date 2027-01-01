package com.hms.modules.patient.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

import com.hms.modules.patient.entity.PatientVital;
public interface PatientVitalRepository extends JpaRepository<PatientVital, UUID> {

    Page<PatientVital> findByPatientId(UUID patientId, Pageable pageable);

    Page<PatientVital> findByPatientIdAndOpdVisitIdIn(
            UUID patientId, java.util.Collection<UUID> opdVisitIds, Pageable pageable);

    Optional<PatientVital> findByIdAndPatientId(UUID id, UUID patientId);
}
