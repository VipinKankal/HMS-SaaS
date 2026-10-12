package com.hms.laboratory;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface LabReportRepository extends JpaRepository<LabReport, UUID> {

    Optional<LabReport> findFirstByLabOrderIdOrderByCreatedAtDesc(UUID labOrderId);
}