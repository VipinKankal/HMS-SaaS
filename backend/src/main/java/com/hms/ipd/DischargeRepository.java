package com.hms.ipd;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface DischargeRepository extends JpaRepository<Discharge, UUID> {

    Optional<Discharge> findFirstByAdmissionIdOrderByCreatedAtDesc(UUID admissionId);

    boolean existsByAdmissionId(UUID admissionId);
}
