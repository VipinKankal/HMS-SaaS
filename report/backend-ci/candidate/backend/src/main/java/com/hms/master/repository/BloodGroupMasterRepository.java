package com.hms.modules.master.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

import com.hms.modules.master.entity.BloodGroupMaster;
public interface BloodGroupMasterRepository extends JpaRepository<BloodGroupMaster, UUID> {

    Page<BloodGroupMaster> findByStatus(String status, Pageable pageable);
}
