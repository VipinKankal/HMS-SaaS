package com.hms.modules.doctor.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

import com.hms.modules.doctor.entity.DoctorLeave;
public interface DoctorLeaveRepository extends JpaRepository<DoctorLeave, UUID> {

    Page<DoctorLeave> findByDoctorId(UUID doctorId, Pageable pageable);

    List<DoctorLeave> findByDoctorId(UUID doctorId);
    org.springframework.data.domain.Page<DoctorLeave> findByDoctorIdAndBranchId(UUID doctorId, UUID branchId, org.springframework.data.domain.Pageable pageable);
    java.util.List<DoctorLeave> findByDoctorIdAndBranchId(UUID doctorId, UUID branchId);
}
