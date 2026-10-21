package com.hms.modules.clinical.repository;


import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

import com.hms.modules.clinical.entity.Prescription;
public interface PrescriptionRepository extends JpaRepository<Prescription, UUID> {

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select p from Prescription p where p.id = :id")
    java.util.Optional<Prescription> findForUpdate(@org.springframework.data.repository.query.Param("id") UUID id);

    List<Prescription> findByOpdVisitId(UUID opdVisitId);

    List<Prescription> findByPatientId(UUID patientId);

    @org.springframework.data.jpa.repository.Query("select r from Prescription r, Patient p where r.patientId = p.id and p.id = :patientId and p.organizationId = :organizationId and r.status in ('ACTIVE','COMPLETED')")
    List<Prescription> findPortalPrescriptions(
            @org.springframework.data.repository.query.Param("patientId") UUID patientId,
            @org.springframework.data.repository.query.Param("organizationId") UUID organizationId);
}
