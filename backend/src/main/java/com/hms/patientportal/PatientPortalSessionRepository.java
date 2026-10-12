package com.hms.patientportal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface PatientPortalSessionRepository extends JpaRepository<PatientPortalSession, UUID> {

    Optional<PatientPortalSession> findByTokenHash(String tokenHash);

    long deleteByExpiresAtBefore(Instant cutoff);
}