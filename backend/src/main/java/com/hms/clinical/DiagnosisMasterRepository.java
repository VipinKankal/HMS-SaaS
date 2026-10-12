package com.hms.clinical;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface DiagnosisMasterRepository extends JpaRepository<DiagnosisMaster, UUID> {

    Page<DiagnosisMaster> findByStatus(String status, Pageable pageable);
}
