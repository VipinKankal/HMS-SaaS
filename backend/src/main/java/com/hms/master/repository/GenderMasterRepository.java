package com.hms.master.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

import com.hms.master.entity.GenderMaster;
public interface GenderMasterRepository extends JpaRepository<GenderMaster, UUID> {

    Page<GenderMaster> findByStatus(String status, Pageable pageable);
}
