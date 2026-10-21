package com.hms.modules.appointment.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.hms.modules.appointment.entity.Appointment;
public interface AppointmentRepository extends JpaRepository<Appointment, UUID>, JpaSpecificationExecutor<Appointment> {

    @Query("select a from Appointment a where a.organizationId = :org and a.branchId = :branch and (:doctor is null or a.doctorId = :doctor) and (:patient is null or a.patientId = :patient) and (cast(:status as string) is null or a.status = :status) and (:start is null or a.scheduledStartAt >= :start) and (:end is null or a.scheduledStartAt < :end)")
    Page<Appointment> search(@Param("org") UUID org, @Param("branch") UUID branch,
            @Param("doctor") UUID doctor, @Param("patient") UUID patient, @Param("status") String status,
            @Param("start") Instant start, @Param("end") Instant end, Pageable pageable);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Appointment a where a.id = :id")
    java.util.Optional<Appointment> findForUpdate(@Param("id") UUID id);

    org.springframework.data.domain.Page<Appointment> findByPatientIdAndOrganizationId(UUID patientId, UUID organizationId, org.springframework.data.domain.Pageable pageable);

    Page<Appointment> findByDoctorId(UUID doctorId, Pageable pageable);

    Page<Appointment> findByPatientId(UUID patientId, Pageable pageable);

    Page<Appointment> findByStatus(String status, Pageable pageable);

    Page<Appointment> findByOrganizationIdAndBranchIdAndScheduledStartAtGreaterThanEqualAndScheduledStartAtLessThan(
            UUID organizationId, UUID branchId, Instant start, Instant end, Pageable pageable);

    List<Appointment> findByDoctorIdAndScheduledStartAtBetween(UUID doctorId, Instant start, Instant end);

    List<Appointment> findByDoctorIdAndStatusIn(UUID doctorId, List<String> statuses);

    @Query("SELECT a FROM Appointment a WHERE a.doctorId = :doctorId AND a.scheduledStartAt < :end AND a.scheduledEndAt > :start")
    List<Appointment> findOverlappingAppointments(@Param("doctorId") UUID doctorId,
                                                  @Param("start") Instant start,
                                                  @Param("end") Instant end);

    boolean existsByDoctorIdAndScheduledStartAtAndStatusNotIn(UUID doctorId, Instant startAt,
                                                              List<String> excludedStatuses);

    @Query("""
            select count(a) from Appointment a
            where a.organizationId = :org
              and (:branchId is null or a.branchId = :branchId)
              and (:doctorId is null or a.doctorId = :doctorId)
              and (:status is null or a.status = :status)
              and a.scheduledStartAt >= :start and a.scheduledStartAt < :end
            """)
    long countForOwner(@Param("org") UUID org, @Param("branchId") UUID branchId,
                       @Param("doctorId") UUID doctorId, @Param("status") String status,
                       @Param("start") Instant start, @Param("end") Instant end);
}
