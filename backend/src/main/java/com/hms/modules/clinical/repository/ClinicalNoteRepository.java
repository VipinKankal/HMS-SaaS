package com.hms.modules.clinical.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.hms.modules.clinical.entity.ClinicalNote;
public interface ClinicalNoteRepository extends JpaRepository<ClinicalNote, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select n from ClinicalNote n where n.id = :id")
    Optional<ClinicalNote> findForUpdate(@Param("id") UUID id);

    List<ClinicalNote> findByOpdVisitId(UUID opdVisitId);
    List<ClinicalNote> findByPatientId(UUID patientId);
    List<ClinicalNote> findByConsultationId(UUID consultationId);
}
