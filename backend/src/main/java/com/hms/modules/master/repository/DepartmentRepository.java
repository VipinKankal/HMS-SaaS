package com.hms.modules.master.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.UUID;
import java.util.List;

import com.hms.modules.master.entity.Department;
public interface DepartmentRepository extends JpaRepository<Department, UUID> {

    Page<Department> findByOrganizationIdAndBranchId(
            UUID organizationId, UUID branchId, Pageable pageable);

    Page<Department> findByOrganizationIdAndBranchIdAndStatus(
            UUID organizationId, UUID branchId, String status, Pageable pageable);

    java.util.Optional<Department> findByIdAndOrganizationId(UUID id, UUID organizationId);

    java.util.Optional<Department> findByIdAndOrganizationIdAndBranchId(
            UUID id, UUID organizationId, UUID branchId);

    Page<Department> findByBranchId(UUID branchId, Pageable pageable);

    Page<Department> findByBranchIdAndStatus(UUID branchId, String status, Pageable pageable);

    java.util.List<Department> findByBranchIdAndStatus(UUID branchId, String status);

    boolean existsByBranchIdAndCodeIgnoreCase(UUID branchId, String code);

    boolean existsByBranchIdAndCodeIgnoreCaseAndIdNot(UUID branchId, String code, UUID id);

    boolean existsByIdAndOrganizationIdAndBranchId(UUID id, UUID organizationId, UUID branchId);

    @Query("""
            select d
            from Department d
            where d.organizationId = :organizationId
              and d.branchId = :branchId
              and d.status = 'ACTIVE'
              and exists (
                  select 1
                  from DoctorProfile doctor, User user, UserBranch userBranch,
                       UserRole userRole, Role role, UserDepartment userDepartment
                  where doctor.userId = user.id
                    and user.organizationId = :organizationId
                    and user.status = 'ACTIVE'
                    and doctor.status = 'ACTIVE'
                    and userBranch.userId = user.id
                    and userBranch.organizationId = :organizationId
                    and userBranch.branchId = :branchId
                    and userBranch.status = 'ACTIVE'
                    and userRole.userId = user.id
                    and userRole.organizationId = :organizationId
                    and userRole.branchId = :branchId
                    and userRole.status = 'ACTIVE'
                    and userRole.roleId = role.id
                    and role.code = 'DOCTOR'
                    and role.status = 'ACTIVE'
                    and userDepartment.userId = user.id
                    and userDepartment.departmentId = d.id
                    and userDepartment.status = 'ACTIVE'
              )
            order by d.name
            """)
    List<Department> findBookingDepartments(
            @org.springframework.data.repository.query.Param("organizationId") UUID organizationId,
            @org.springframework.data.repository.query.Param("branchId") UUID branchId);

    @Query("""
            select ud.departmentId, d.status, count(d.id)
            from DoctorProfile d, UserDepartment ud, Department department
            where d.userId = ud.userId
              and ud.departmentId = department.id
              and ud.status = 'ACTIVE'
              and department.organizationId = :organizationId
              and department.branchId = :branchId
              and department.status = 'ACTIVE'
            group by ud.departmentId, d.status
            """)
    List<Object[]> findDoctorStatusCounts(
            @org.springframework.data.repository.query.Param("organizationId") UUID organizationId,
            @org.springframework.data.repository.query.Param("branchId") UUID branchId);
}
