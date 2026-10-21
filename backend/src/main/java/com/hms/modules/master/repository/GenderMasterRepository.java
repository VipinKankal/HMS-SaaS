package com.hms.modules.master.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

import com.hms.modules.master.entity.GenderMaster;
public interface GenderMasterRepository extends JpaRepository<GenderMaster, UUID> {

    Page<GenderMaster> findByStatus(String status, Pageable pageable);
}
