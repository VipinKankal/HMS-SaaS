package com.hms.patient;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.UUID;

public interface PatientRepository extends JpaRepository<Patient, UUID> {

    boolean existsByOrganizationIdAndUhid(UUID organizationId, String uhid);

    @Query("""
            select p from Patient p
            where p.organizationId = :organizationId
              and (:status is null or p.status = :status)
              and (:genderId is null or p.genderId = :genderId)
              and (:dateOfBirth is null or p.dateOfBirth = :dateOfBirth)
              and (:uhid is null or lower(p.uhid) = lower(:uhid))
              and (:q is null or (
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
}
