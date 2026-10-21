package com.hms.modules.patientportal.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

import com.hms.modules.patientportal.entity.PatientPortalCredential;
public interface PatientPortalCredentialRepository extends JpaRepository<PatientPortalCredential, UUID> {

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select c from PatientPortalCredential c where c.portalAccountId = :accountId")
    Optional<PatientPortalCredential> findForUpdateByPortalAccountId(
            @org.springframework.data.repository.query.Param("accountId") UUID accountId);

    Optional<PatientPortalCredential> findByPortalAccountId(UUID portalAccountId);
}
