package com.hms.modules.doctor.repository;


import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

import com.hms.modules.doctor.entity.DoctorProfile;
public interface DoctorProfileRepository extends JpaRepository<DoctorProfile, UUID> {

    boolean existsByUserId(UUID userId);

    @org.springframework.data.jpa.repository.Query("select d from DoctorProfile d, User u where d.userId=u.id and u.organizationId=:org and (:status is null or d.status=:status) and (:specialization is null or d.specialization=:specialization)")
    Page<DoctorProfile> search(@org.springframework.data.repository.query.Param("org") UUID organization,
            @org.springframework.data.repository.query.Param("status") String status,
            @org.springframework.data.repository.query.Param("specialization") String specialization, Pageable pageable);

Page<DoctorProfile> findByStatus(String status, Pageable pageable);

    Page<DoctorProfile> findBySpecialization(String specialization, Pageable pageable);

    @org.springframework.data.jpa.repository.Query("""
            select d from DoctorProfile d, User u
            where d.userId = u.id and u.organizationId = :org
              and (:status is null or d.status = :status)
            order by u.lastName, u.firstName
            """)
    java.util.List<DoctorProfile> findByOrganization(@org.springframework.data.repository.query.Param("org") UUID organization,
            @org.springframework.data.repository.query.Param("status") String status);

    @org.springframework.data.jpa.repository.Query("""
            select d from DoctorProfile d join UserBranch ub on ub.userId = d.userId
            where ub.organizationId = :organization and ub.branchId = :branch and ub.status = 'ACTIVE'
              and (:status is null or d.status = :status)
            """)
    Page<DoctorProfile> findByOrganizationAndBranch(@org.springframework.data.repository.query.Param("organization") UUID organization,
            @org.springframework.data.repository.query.Param("branch") UUID branch,
            @org.springframework.data.repository.query.Param("status") String status, Pageable pageable);

    @org.springframework.data.jpa.repository.Query("""
            select count(d) > 0 from DoctorProfile d join UserBranch ub on ub.userId = d.userId
            where d.id = :doctorId and ub.organizationId = :organization and ub.branchId = :branch and ub.status = 'ACTIVE'
            """)
    boolean existsByIdAndOrganizationAndBranch(@org.springframework.data.repository.query.Param("doctorId") UUID doctorId,
            @org.springframework.data.repository.query.Param("organization") UUID organization,
            @org.springframework.data.repository.query.Param("branch") UUID branch);
}
