package com.hms.ipd;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface AdmissionRepository extends JpaRepository<Admission, UUID> {

    @Query("""
            select a from Admission a
            where (:patientId is null or a.patientId = :patientId)
              and (:doctorId is null or a.admittingDoctorId = :doctorId)
              and (:status is null or a.status = :status)
            """)
    Page<Admission> search(@Param("patientId") UUID patientId,
                           @Param("doctorId") UUID doctorId,
                           @Param("status") String status,
                           Pageable pageable);
}
