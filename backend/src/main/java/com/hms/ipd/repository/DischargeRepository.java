package com.hms.ipd.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

import com.hms.ipd.entity.Discharge;
public interface DischargeRepository extends JpaRepository<Discharge, UUID> {

    Optional<Discharge> findFirstByAdmissionIdOrderByCreatedAtDesc(UUID admissionId);

    boolean existsByAdmissionId(UUID admissionId);
}
