package com.hms.opd.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

import com.hms.opd.entity.OpdVisit;
public interface OpdVisitRepository extends JpaRepository<OpdVisit, UUID> {

    @org.springframework.data.jpa.repository.Query("select v from OpdVisit v where v.organizationId=:org and v.branchId=:branch and (:patient is null or v.patientId=:patient) and (:doctor is null or v.doctorId=:doctor) and (:status is null or v.status=:status) and (:start is null or v.createdAt>=:start) and (:end is null or v.createdAt<:end)")
    org.springframework.data.domain.Page<OpdVisit> search(
            @org.springframework.data.repository.query.Param("org") UUID org,
            @org.springframework.data.repository.query.Param("branch") UUID branch,
            @org.springframework.data.repository.query.Param("patient") UUID patient,
            @org.springframework.data.repository.query.Param("doctor") UUID doctor,
            @org.springframework.data.repository.query.Param("status") String status,
            @org.springframework.data.repository.query.Param("start") java.time.Instant start,
            @org.springframework.data.repository.query.Param("end") java.time.Instant end,
            org.springframework.data.domain.Pageable pageable);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select v from OpdVisit v where v.id=:id")
    java.util.Optional<OpdVisit> findForUpdate(@org.springframework.data.repository.query.Param("id") UUID id);

    boolean existsByAppointmentId(UUID appointmentId);

    org.springframework.data.domain.Page<OpdVisit> findByPatientIdAndOrganizationId(UUID patientId, UUID organizationId, org.springframework.data.domain.Pageable pageable);

    Page<OpdVisit> findByPatientId(UUID patientId, Pageable pageable);

    Page<OpdVisit> findByDoctorId(UUID doctorId, Pageable pageable);

    Page<OpdVisit> findByStatus(String status, Pageable pageable);

    Page<OpdVisit> findByPatientIdAndStatus(UUID patientId, String status, Pageable pageable);

    Page<OpdVisit> findByDoctorIdAndStatus(UUID doctorId, String status, Pageable pageable);
}
