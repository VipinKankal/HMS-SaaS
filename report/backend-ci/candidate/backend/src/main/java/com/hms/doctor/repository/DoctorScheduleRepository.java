package com.hms.modules.doctor.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

import com.hms.modules.doctor.entity.DoctorSchedule;
public interface DoctorScheduleRepository extends JpaRepository<DoctorSchedule, UUID> {

    Page<DoctorSchedule> findByDoctorId(UUID doctorId, Pageable pageable);

    List<DoctorSchedule> findByDoctorId(UUID doctorId);
    org.springframework.data.domain.Page<DoctorSchedule> findByDoctorIdAndBranchId(UUID doctorId, UUID branchId, org.springframework.data.domain.Pageable pageable);
    java.util.List<DoctorSchedule> findByDoctorIdAndBranchId(UUID doctorId, UUID branchId);
}
