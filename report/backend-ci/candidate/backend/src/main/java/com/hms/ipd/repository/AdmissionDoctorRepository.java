package com.hms.ipd.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.ipd.entity.AdmissionDoctor;
public interface AdmissionDoctorRepository extends JpaRepository<AdmissionDoctor, UUID> {

    List<AdmissionDoctor> findByAdmissionIdOrderByAssignedAtAsc(UUID admissionId);

    List<AdmissionDoctor> findByAdmissionIdAndStatusOrderByAssignedAtAsc(UUID admissionId, String status);

    Optional<AdmissionDoctor> findFirstByAdmissionIdAndDoctorIdAndStatus(UUID admissionId, UUID doctorId, String status);

    boolean existsByAdmissionIdAndDoctorIdAndStatus(UUID admissionId, UUID doctorId, String status);
}
