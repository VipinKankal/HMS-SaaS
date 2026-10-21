package com.hms.modules.ipd.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

import com.hms.modules.ipd.entity.Discharge;
public interface DischargeRepository extends JpaRepository<Discharge, UUID> {

    Optional<Discharge> findFirstByAdmissionIdOrderByCreatedAtDesc(UUID admissionId);

    boolean existsByAdmissionId(UUID admissionId);
}
