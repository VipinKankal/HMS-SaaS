package com.hms.modules.patient.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

import com.hms.modules.patient.entity.PatientContact;
public interface PatientContactRepository extends JpaRepository<PatientContact, UUID> {

    Page<PatientContact> findByPatientId(UUID patientId, Pageable pageable);

    Optional<PatientContact> findByIdAndPatientId(UUID id, UUID patientId);
}
