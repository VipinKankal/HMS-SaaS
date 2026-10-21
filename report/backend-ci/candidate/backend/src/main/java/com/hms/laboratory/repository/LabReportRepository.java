package com.hms.modules.laboratory.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

import com.hms.modules.laboratory.entity.LabReport;
public interface LabReportRepository extends JpaRepository<LabReport, UUID> {

    Optional<LabReport> findFirstByLabOrderIdOrderByCreatedAtDesc(UUID labOrderId);
}