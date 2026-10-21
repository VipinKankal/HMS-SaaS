package com.hms.modules.radiology.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

import com.hms.modules.radiology.entity.RadiologyReport;
public interface RadiologyReportRepository extends JpaRepository<RadiologyReport, UUID> {

    Optional<RadiologyReport> findFirstByRadiologyStudyIdOrderByCreatedAtDesc(UUID radiologyStudyId);
}