package com.hms.modules.doctor.repository;


import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;
import java.util.List;

import com.hms.modules.doctor.entity.DoctorProfile;
import com.hms.modules.doctor.dto.response.DoctorBookingOptionResponse;
public interface DoctorProfileRepository extends JpaRepository<DoctorProfile, UUID> {

    boolean existsByUserId(UUID userId);

    boolean existsByUserIdAndStatus(UUID userId, String status);

    boolean existsByUserIdAndStatusAndIdNot(UUID userId, String status, UUID id);

    @org.springframework.data.jpa.repository.Query("select d from DoctorProfile d, User u where d.userId=u.id and u.organizationId=:org and (:status is null or d.status=:status) and (:specialization is null or d.specialization=:specialization)")
    Page<DoctorProfile> search(@org.springframework.data.repository.query.Param("org") UUID organization,
            @org.springframework.data.repository.query.Param("status") String status,
            @org.springframework.data.repository.query.Param("specialization") String specialization, Pageable pageable);

Page<DoctorProfile> findByStatus(String status, Pageable pageable);

    Page<DoctorProfile> findBySpecialization(String specialization, Pageable pageable);

@org.springframework.data.jpa.repository.Query("""
        select count(distinct d) > 0
        from DoctorProfile d, User u, UserBranch ub, UserRole ur, Role r,
             UserDepartment ud, Department department
        where d.id = :doctorId
          and d.userId = u.id
          and d.status = 'ACTIVE'
          and u.organizationId = :organizationId
          and u.status = 'ACTIVE'
          and ub.userId = u.id
          and ub.organizationId = :organizationId
          and ub.branchId = :branchId
          and ub.status = 'ACTIVE'
          and ur.userId = u.id
          and ur.organizationId = :organizationId
          and ur.branchId = :branchId
          and ur.status = 'ACTIVE'
          and ur.roleId = r.id
          and r.code = 'DOCTOR'
          and r.status = 'ACTIVE'
          and ud.userId = u.id
          and ud.status = 'ACTIVE'
          and department.id = ud.departmentId
          and department.organizationId = :organizationId
          and department.branchId = :branchId
          and department.status = 'ACTIVE'
        """)
boolean existsEligibleForAdmission(
        @org.springframework.data.repository.query.Param("doctorId") UUID doctorId,
        @org.springframework.data.repository.query.Param("organizationId") UUID organizationId,
        @org.springframework.data.repository.query.Param("branchId") UUID branchId);

        @org.springframework.data.jpa.repository.Query("""
                select distinct new com.hms.modules.doctor.dto.response.DoctorBookingOptionResponse(
                    d.id, u.id, u.firstName, u.middleName, u.lastName, d.qualification,
                    d.consultationDurationMinutes)
                from DoctorProfile d, User u, UserBranch ub, UserRole ur, Role r,
                     UserDepartment ud, Department department
                where d.userId = u.id
                  and u.organizationId = :organizationId
                  and u.status = 'ACTIVE'
                  and d.status = 'ACTIVE'
                  and ub.userId = u.id
                  and ub.organizationId = :organizationId
                  and ub.branchId = :branchId
                  and ub.status = 'ACTIVE'
                  and ur.userId = u.id
                  and ur.organizationId = :organizationId
                  and ur.branchId = :branchId
                  and ur.status = 'ACTIVE'
                  and ur.roleId = r.id
                  and r.code = 'DOCTOR'
                  and r.status = 'ACTIVE'
                  and ud.userId = u.id
                  and ud.status = 'ACTIVE'
                  and (:departmentId is null or ud.departmentId = :departmentId)
                  and department.id = ud.departmentId
                  and department.organizationId = :organizationId
                  and department.branchId = :branchId
                  and department.status = 'ACTIVE'
                order by u.lastName, u.firstName, d.id
                """)
        List<DoctorBookingOptionResponse> findBookingOptions(
                @org.springframework.data.repository.query.Param("organizationId") UUID organizationId,
                @org.springframework.data.repository.query.Param("branchId") UUID branchId,
                @org.springframework.data.repository.query.Param("departmentId") UUID departmentId);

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
              and (:specialization is null or d.specialization = :specialization)
            """)
    Page<DoctorProfile> findByOrganizationAndBranch(@org.springframework.data.repository.query.Param("organization") UUID organization,
            @org.springframework.data.repository.query.Param("branch") UUID branch,
            @org.springframework.data.repository.query.Param("status") String status,
            @org.springframework.data.repository.query.Param("specialization") String specialization,
            Pageable pageable);

    @org.springframework.data.jpa.repository.Query("""
            select count(d) > 0 from DoctorProfile d join UserBranch ub on ub.userId = d.userId
            where d.id = :doctorId and ub.organizationId = :organization and ub.branchId = :branch and ub.status = 'ACTIVE'
            """)
    boolean existsByIdAndOrganizationAndBranch(@org.springframework.data.repository.query.Param("doctorId") UUID doctorId,
            @org.springframework.data.repository.query.Param("organization") UUID organization,
            @org.springframework.data.repository.query.Param("branch") UUID branch);
}
