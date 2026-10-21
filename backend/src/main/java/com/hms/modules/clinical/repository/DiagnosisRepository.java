package com.hms.modules.clinical.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

import com.hms.modules.clinical.entity.Diagnosis;
public interface DiagnosisRepository extends JpaRepository<Diagnosis, UUID> {

    List<Diagnosis> findByOpdVisitId(UUID opdVisitId);
    List<Diagnosis> findByPatientId(UUID patientId);
}
