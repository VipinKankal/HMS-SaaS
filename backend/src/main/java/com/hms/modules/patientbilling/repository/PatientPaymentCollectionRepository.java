package com.hms.modules.patientbilling.repository;

import com.hms.modules.patientbilling.entity.PatientPaymentCollection;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

public interface PatientPaymentCollectionRepository
        extends JpaRepository<PatientPaymentCollection, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from PatientPaymentCollection c where c.id = :id")
    Optional<PatientPaymentCollection> findForUpdate(@Param("id") UUID id);
}
