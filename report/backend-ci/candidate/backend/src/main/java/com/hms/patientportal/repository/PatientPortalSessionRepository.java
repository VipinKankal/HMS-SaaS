package com.hms.modules.patientportal.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.patientportal.entity.PatientPortalSession;
public interface PatientPortalSessionRepository extends JpaRepository<PatientPortalSession, UUID> {

    Optional<PatientPortalSession> findByTokenHash(String tokenHash);

    long deleteByExpiresAtBefore(Instant cutoff);
}