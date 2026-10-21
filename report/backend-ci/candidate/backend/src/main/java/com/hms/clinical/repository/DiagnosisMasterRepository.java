package com.hms.modules.clinical.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

import com.hms.modules.clinical.entity.DiagnosisMaster;
public interface DiagnosisMasterRepository extends JpaRepository<DiagnosisMaster, UUID> {

    Page<DiagnosisMaster> findByStatus(String status, Pageable pageable);
}
