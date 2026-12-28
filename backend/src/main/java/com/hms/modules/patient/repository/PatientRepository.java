package com.hms.modules.patient.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import com.hms.modules.patient.entity.Patient;
public interface PatientRepository extends JpaRepository<Patient, UUID>, JpaSpecificationExecutor<Patient> {

    interface PatientLastVisitProjection {
        UUID getPatientId();
        Instant getLastVisitAt();
    }

    @Query(value = """
            select eligible.patient_id as \"patientId\", max(eligible.visit_at) as \"lastVisitAt\"
            from (
                select a.patient_id, coalesce(a.updated_at, a.scheduled_start_at) as visit_at
                from appointments a
                where a.patient_id in (:patientIds)
                  and a.organization_id = :organizationId
                  and (:branchId is null or a.branch_id = :branchId)
                  and a.status in ('CHECKED_IN', 'COMPLETED')
                union all
                select v.patient_id, coalesce(v.completed_at, v.check_in_at, v.consultation_started_at) as visit_at
                from opd_visits v
                where v.patient_id in (:patientIds)
                  and v.organization_id = :organizationId
                  and (:branchId is null or v.branch_id = :branchId)
                  and v.status in ('REGISTERED', 'WAITING', 'IN_CONSULTATION', 'COMPLETED')
            ) eligible
            where eligible.visit_at is not null
            group by eligible.patient_id
            """, nativeQuery = true)
    List<PatientLastVisitProjection> findLastVisitsForPatients(
            @Param("patientIds") Collection<UUID> patientIds,
            @Param("organizationId") UUID organizationId,
            @Param("branchId") UUID branchId);

    java.util.Optional<Patient> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Patient p where p.id = :id and p.organizationId = :organizationId")
    java.util.Optional<Patient> findForAdmissionByIdAndOrganizationId(
            @Param("id") UUID id, @Param("organizationId") UUID organizationId);

    java.util.Optional<Patient> findByIdAndOrganizationIdAndBranchId(
            UUID id, UUID organizationId, UUID branchId);

    java.util.Optional<Patient> findFirstByOrganizationIdAndBranchIdAndUhidIgnoreCase(UUID organizationId, UUID branchId, String uhid);

    boolean existsByOrganizationIdAndUhid(UUID organizationId, String uhid);

    java.util.List<Patient> findByOrganizationIdAndBranchIdAndFirstNameIgnoreCaseAndLastNameIgnoreCaseAndDateOfBirth(
            UUID organizationId, UUID branchId, String firstName, String lastName, LocalDate dateOfBirth);

    @Query("""
            select count(c) from PatientContact c
            join c.patient p
            where p.organizationId = :organizationId
              and (:branchId is null or p.branchId = :branchId)
              and c.contactType = 'MOBILE'
              and c.contactValue = :mobileNumber
            """)
    long countByOrganizationBranchAndMobileNumber(
            @Param("organizationId") UUID organizationId,
            @Param("branchId") UUID branchId,
            @Param("mobileNumber") String mobileNumber);

    @Query("""
            select p from Patient p
            where p.organizationId = :organizationId
              and (cast(:status as string) is null or p.status = :status)
              and (:genderId is null or p.genderId = :genderId)
              and (:dateOfBirth is null or p.dateOfBirth = :dateOfBirth)
              and (cast(:uhid as string) is null or lower(p.uhid) = lower(:uhid))
              and (cast(:q as string) is null or (
                    lower(p.uhid) like lower(concat(concat('%', :q), '%'))
                 or lower(p.firstName) like lower(concat(concat('%', :q), '%'))
                 or lower(coalesce(p.middleName, '')) like lower(concat(concat('%', :q), '%'))
                 or lower(p.lastName) like lower(concat(concat('%', :q), '%'))))
            """)
    Page<Patient> search(@Param("organizationId") UUID organizationId,
                         @Param("q") String q,
                         @Param("uhid") String uhid,
                         @Param("status") String status,
                         @Param("genderId") UUID genderId,
                         @Param("dateOfBirth") LocalDate dateOfBirth,
                         Pageable pageable);

    @Query("""
            select distinct p from Patient p join p.identifiers i
            where p.organizationId = :organizationId
              and upper(i.identifierType) in ('AADHAAR', 'AADHAR')
              and i.identifierValue = :aadhaarNumber
            """)
    java.util.Optional<Patient> findByOrganizationIdAndAadhaarNumber(
            @Param("organizationId") UUID organizationId,
            @Param("aadhaarNumber") String aadhaarNumber);
}
