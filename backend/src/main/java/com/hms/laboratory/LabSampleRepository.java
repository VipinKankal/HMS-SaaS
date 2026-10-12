package com.hms.laboratory;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LabSampleRepository extends JpaRepository<LabSample, UUID> {

    List<LabSample> findByLabOrderId(UUID labOrderId);

    Optional<LabSample> findByIdAndLabOrderId(UUID id, UUID labOrderId);
}