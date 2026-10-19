package com.hms.doctor.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

import com.hms.doctor.entity.DoctorFee;
public interface DoctorFeeRepository extends JpaRepository<DoctorFee, UUID> {

    Page<DoctorFee> findByDoctorId(UUID doctorId, Pageable pageable);

    List<DoctorFee> findByDoctorId(UUID doctorId);
    org.springframework.data.domain.Page<DoctorFee> findByDoctorIdAndBranchId(UUID doctorId, UUID branchId, org.springframework.data.domain.Pageable pageable);
    java.util.List<DoctorFee> findByDoctorIdAndBranchId(UUID doctorId, UUID branchId);

    java.util.Optional<DoctorFee> findFirstByDoctorIdAndBranchIdAndAppointmentTypeIdIsNullOrAppointmentTypeId(
            UUID doctorId, UUID branchId, UUID appointmentTypeId);
}
