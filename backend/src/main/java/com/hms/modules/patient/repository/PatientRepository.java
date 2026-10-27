package com.hms.modules.patient.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.UUID;

import com.hms.modules.patient.entity.Patient;
public interface PatientRepository extends JpaRepository<Patient, UUID>, JpaSpecificationExecutor<Patient> {

    java.util.Optional<Patient> findFirstByOrganizationIdAndBranchIdAndUhidIgnoreCase(UUID organizationId, UUID branchId, String uhid);

    boolean existsByOrganizationIdAndUhid(UUID organizationId, String uhid);

    java.util.List<Patient> findByOrganizationIdAndBranchIdAndFirstNameIgnoreCaseAndLastNameIgnoreCaseAndDateOfBirth(
            UUID organizationId, UUID branchId, String firstName, String lastName, LocalDate dateOfBirth);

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
            select distinct p from Patient p
            left join p.contacts c
            left join p.identifiers i
            where p.organizationId = :organizationId
              and (:branchId is null or p.branchId = :branchId)
              and (cast(:status as string) is null or p.status = :status)
              and (:genderId is null or p.genderId = :genderId)
              and (:dateOfBirth is null or p.dateOfBirth = :dateOfBirth)
              and (cast(:uhid as string) is null or lower(p.uhid) = lower(:uhid))
              and (cast(:q as string) is null or (
                    lower(p.uhid) like lower(concat(concat('%', :q), '%'))
                 or lower(p.firstName) like lower(concat(concat('%', :q), '%'))
                 or lower(coalesce(p.middleName, '')) like lower(concat(concat('%', :q), '%'))
                 or lower(p.lastName) like lower(concat(concat('%', :q), '%'))
                 or lower(c.contactValue) like lower(concat(concat('%', :q), '%'))
                 or lower(i.identifierValue) like lower(concat(concat('%', :q), '%'))))
            """)
    Page<Patient> searchWithContactsAndIdentifiers(@Param("organizationId") UUID organizationId,
                                                    @Param("branchId") UUID branchId,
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
