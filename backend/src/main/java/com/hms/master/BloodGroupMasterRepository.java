package com.hms.master;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface BloodGroupMasterRepository extends JpaRepository<BloodGroupMaster, UUID> {

    Page<BloodGroupMaster> findByStatus(String status, Pageable pageable);
}
