package com.hms.modules.clinical.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

import com.hms.modules.clinical.entity.Consultation;
public interface ConsultationRepository extends JpaRepository<Consultation, UUID> {

    List<Consultation> findByOpdVisitId(UUID opdVisitId);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select c from Consultation c where c.id = :id")
    java.util.Optional<Consultation> findForUpdate(@org.springframework.data.repository.query.Param("id") UUID id);
}
