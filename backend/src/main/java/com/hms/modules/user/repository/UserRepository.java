package com.hms.modules.user.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.user.entity.User;
public interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select u from User u where u.id = :id")
    java.util.Optional<User> findByIdForUpdate(@org.springframework.data.repository.query.Param("id") UUID id);

    Optional<User> findFirstByEmailIgnoreCase(String email);

    List<User> findTop2ByEmailIgnoreCase(String email);
    List<User> findTop2ByEmailIgnoreCaseAndOrganizationIdIsNull(String email);
    List<User> findTop2ByEmailIgnoreCaseAndOrganizationId(String email, UUID organizationId);

    Optional<User> findFirstByEmailIgnoreCaseAndOrganizationIdIsNull(String email);

    Optional<User> findFirstByEmailIgnoreCaseAndStatus(String email, String status);

    List<User> findByOrganizationIdOrderByFirstNameAsc(UUID organizationId);

    boolean existsByEmailIgnoreCaseAndOrganizationId(String email, UUID organizationId);

    @Query("select count(distinct u) > 0 from User u, UserRole ur, Role r "
            + "where ur.userId = u.id and ur.roleId = r.id and ur.status = 'ACTIVE' "
            + "and r.code = :roleCode and u.organizationId = :organizationId")
    boolean existsByOrganizationIdAndRoleCode(@Param("organizationId") UUID organizationId,
                                               @Param("roleCode") String roleCode);

    @Query("select distinct u.id from User u, UserRole ur, Role r "
            + "where ur.userId = u.id and ur.roleId = r.id and ur.status = 'ACTIVE' "
            + "and r.status = 'ACTIVE' and r.code = 'SUPER_ADMIN' and r.organizationId is null "
            + "and u.organizationId is null and u.status = 'ACTIVE'")
    List<UUID> findActivePlatformSuperAdminIds();

    boolean existsByOrganizationIdAndEmployeeCodeIgnoreCase(UUID organizationId, String employeeCode);

    Page<User> findByStatus(String status, Pageable pageable);

    Page<User> findByOrganizationId(UUID organizationId, Pageable pageable);

    Page<User> findByOrganizationIdAndStatus(UUID organizationId, String status, Pageable pageable);

    @Query("select distinct u from User u, UserBranch ub "
            + "where ub.userId = u.id and ub.status = 'ACTIVE' "
            + "and u.organizationId = :organizationId and ub.branchId in :branchIds")
    Page<User> findBranchScoped(@Param("organizationId") UUID organizationId,
                                @Param("branchIds") Collection<UUID> branchIds,
                                Pageable pageable);

    @Query("select distinct u from User u, UserBranch ub "
            + "where ub.userId = u.id and ub.status = 'ACTIVE' "
            + "and u.organizationId = :organizationId and ub.branchId in :branchIds "
            + "and u.status = :status")
    Page<User> findBranchScopedByStatus(@Param("organizationId") UUID organizationId,
                                        @Param("branchIds") Collection<UUID> branchIds,
                                        @Param("status") String status,
                                        Pageable pageable);

    @Query("select distinct u from User u, UserRole ur, Role r "
            + "where ur.userId = u.id and ur.roleId = r.id and ur.status = 'ACTIVE' "
            + "and r.code = :roleCode and u.organizationId = :organizationId")
    Page<User> findByOrganizationIdAndRoleCode(@Param("organizationId") UUID organizationId,
                                               @Param("roleCode") String roleCode,
                                               Pageable pageable);

    Page<User> findByOrganizationIdAndAccountStatus(UUID organizationId, String accountStatus, Pageable pageable);

    long countByOrganizationIdAndAccountStatus(UUID organizationId, String accountStatus);

    @Query("select distinct u from User u, UserBranch ub "
            + "where ub.userId = u.id and ub.status = 'ACTIVE' "
            + "and u.organizationId = :organizationId and ub.branchId in :branchIds "
            + "and (:accountStatus is null or u.accountStatus = :accountStatus) "
            + "and (:status is null or u.status = :status) "
            + "and (:roleCode is null or u.id in (select ur.userId from UserRole ur, Role r "
            + "where ur.roleId = r.id and ur.status = 'ACTIVE' and r.code = :roleCode)) "
            + "and (:departmentId is null or u.id in (select ud.userId from UserDepartment ud "
            + "where ud.departmentId = :departmentId and ud.status = 'ACTIVE')) "
            + "and (lower(concat(coalesce(u.firstName, ''), ' ', coalesce(u.lastName, ''))) like :query "
            + "or lower(u.email) like :query "
            + "or lower(coalesce(u.employeeCode, '')) like :query)")
    Page<User> searchBranchScoped(@Param("organizationId") UUID organizationId,
                                  @Param("branchIds") Collection<UUID> branchIds,
                                  @Param("accountStatus") String accountStatus,
                                  @Param("status") String status,
                                  @Param("roleCode") String roleCode,
                                  @Param("departmentId") UUID departmentId,
                                  @Param("query") String query,
                                  Pageable pageable);

    @Query("select count(distinct u) from User u, UserBranch ub "
            + "where ub.userId = u.id and ub.status = 'ACTIVE' "
            + "and ub.branchId in :branchIds")
    long countByBranchIdIn(@Param("branchIds") Collection<UUID> branchIds);

    @Query("select count(distinct u) from User u, UserBranch ub "
            + "where ub.userId = u.id and ub.status = 'ACTIVE' "
            + "and u.organizationId = :organizationId and ub.branchId in :branchIds")
    long countBranchScoped(@Param("organizationId") UUID organizationId,
                           @Param("branchIds") Collection<UUID> branchIds);

    @Query("select count(distinct u) from User u, UserBranch ub "
            + "where ub.userId = u.id and ub.status = 'ACTIVE' "
            + "and u.organizationId = :organizationId and ub.branchId in :branchIds "
            + "and u.accountStatus = :accountStatus")
    long countBranchScopedByAccountStatus(@Param("organizationId") UUID organizationId,
                                          @Param("branchIds") Collection<UUID> branchIds,
                                          @Param("accountStatus") String accountStatus);

    @Query("select count(distinct u) from User u, UserBranch ub "
            + "where ub.userId = u.id and ub.status = 'ACTIVE' "
            + "and u.organizationId = :organizationId and ub.branchId in :branchIds "
            + "and u.status = :status")
    long countBranchScopedByStatus(@Param("organizationId") UUID organizationId,
                                   @Param("branchIds") Collection<UUID> branchIds,
                                   @Param("status") String status);
}
