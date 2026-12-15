package com.hms.modules.ipd.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;
import java.util.Optional;
import java.util.Collection;

import com.hms.modules.ipd.entity.Admission;
public interface AdmissionRepository extends JpaRepository<Admission, UUID> {

    Optional<Admission> findByIdAndOrganizationId(UUID id, UUID organizationId);

    boolean existsByOrganizationIdAndPatientIdAndStatusIn(
            UUID organizationId, UUID patientId, Collection<String> statuses);

    boolean existsByOrganizationIdAndPatientIdAndStatusInAndIdNot(
            UUID organizationId, UUID patientId, Collection<String> statuses, UUID excludedAdmissionId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Admission a where a.id = :id and a.organizationId = :organizationId")
    Optional<Admission> findForUpdateByIdAndOrganizationId(
            @Param("id") UUID id, @Param("organizationId") UUID organizationId);

    @Query("""
            select a from Admission a
            where a.organizationId = :organizationId
              and (:branchId is null or a.branchId = :branchId)
              and (:patientId is null or a.patientId = :patientId)
              and (:doctorId is null or a.admittingDoctorId = :doctorId)
              and (:status is null or a.status = :status)
            """)
    Page<Admission> searchForTenant(@Param("organizationId") UUID organizationId,
                                    @Param("branchId") UUID branchId,
                                    @Param("patientId") UUID patientId,
                                    @Param("doctorId") UUID doctorId,
                                    @Param("status") String status,
                                    Pageable pageable);

    @Query("""
            select a from Admission a
            where a.organizationId = :organizationId
              and (:branchId is null or a.branchId = :branchId)
              and (:status is null or a.status = :status)
              and (:patientId is null or a.patientId = :patientId)
              and (:admissionTypeId is null or a.admissionTypeId = :admissionTypeId)
            """)
    Page<Admission> searchByOrgAndBranch(@Param("organizationId") UUID organizationId,
                                          @Param("branchId") UUID branchId,
                                          @Param("status") String status,
                                          @Param("patientId") UUID patientId,
                                          @Param("admissionTypeId") UUID admissionTypeId,
                                          Pageable pageable);

    @Query("""
            select count(a) from Admission a
            where a.organizationId = :organizationId
              and (:branchId is null or a.branchId = :branchId)
              and (:status is null or a.status = :status)
            """)
    long countForOwner(@Param("organizationId") UUID organizationId,
                       @Param("branchId") UUID branchId,
                       @Param("status") String status);

    @Query("""
            select count(a) from Admission a
            where a.organizationId = :organizationId
              and (:branchId is null or a.branchId = :branchId)
              and a.admittedAt >= :start and a.admittedAt < :end
            """)
    long countAdmittedBetween(@Param("organizationId") UUID organizationId,
                              @Param("branchId") UUID branchId,
                              @Param("start") java.time.Instant start,
                              @Param("end") java.time.Instant end);

    @Query("""
            select count(a) from Admission a
            where a.organizationId = :organizationId
              and (:branchId is null or a.branchId = :branchId)
              and a.status = :status
              and a.dischargeAt >= :start and a.dischargeAt < :end
            """)
    long countDischargedBetween(@Param("organizationId") UUID organizationId,
                                @Param("branchId") UUID branchId,
                                @Param("status") String status,
                                @Param("start") java.time.Instant start,
                                @Param("end") java.time.Instant end);

    @Query("""
            select count(a) from Admission a
            where a.organizationId = :organizationId
              and (:branchId is null or a.branchId = :branchId)
              and a.admittingDoctorId = :doctorId
              and (:status is null or a.status = :status)
            """)
    long countForOwnerAndDoctor(@Param("organizationId") UUID organizationId,
                                @Param("branchId") UUID branchId,
                                @Param("doctorId") UUID doctorId,
                                @Param("status") String status);
}
