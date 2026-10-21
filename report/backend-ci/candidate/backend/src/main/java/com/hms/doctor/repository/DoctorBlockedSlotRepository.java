package com.hms.modules.doctor.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

import com.hms.modules.doctor.entity.DoctorBlockedSlot;
public interface DoctorBlockedSlotRepository extends JpaRepository<DoctorBlockedSlot, UUID> {

    Page<DoctorBlockedSlot> findByDoctorId(UUID doctorId, Pageable pageable);

    List<DoctorBlockedSlot> findByDoctorId(UUID doctorId);
    org.springframework.data.domain.Page<DoctorBlockedSlot> findByDoctorIdAndBranchId(UUID doctorId, UUID branchId, org.springframework.data.domain.Pageable pageable);
    java.util.List<DoctorBlockedSlot> findByDoctorIdAndBranchId(UUID doctorId, UUID branchId);
}
