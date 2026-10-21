package com.hms.modules.laboratory.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

import com.hms.modules.laboratory.entity.LabResultValue;
public interface LabResultValueRepository extends JpaRepository<LabResultValue, UUID> {

    List<LabResultValue> findByLabResultId(UUID labResultId);
}