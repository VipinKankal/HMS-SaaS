package com.hms.security.rbac.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.security.rbac.entity.UserRole;
public interface UserRoleRepository extends JpaRepository<UserRole, UUID> {

    List<UserRole> findByUserIdAndStatus(UUID userId, String status);

    List<UserRole> findByUserIdInAndStatus(Collection<UUID> userIds, String status);

    List<UserRole> findByUserId(UUID userId);

    List<UserRole> findByRoleId(UUID roleId);

    boolean existsByUserIdAndRoleIdAndStatus(UUID userId, UUID roleId, String status);

    Optional<UserRole> findFirstByUserIdAndRoleIdAndStatus(UUID userId, UUID roleId, String status);

    boolean existsByRoleId(UUID roleId);

    /** Branch-scoped role distribution (distinct active staff per role code) for dashboards. */
    @Query("select r.code, count(distinct u.id) from UserRole ur, Role r, User u, UserBranch ub "
            + "where ur.roleId = r.id and ur.status = 'ACTIVE' and ur.userId = u.id "
            + "and ub.userId = u.id and ub.status = 'ACTIVE' "
            + "and u.organizationId = :organizationId and ub.branchId in :branchIds "
            + "group by r.code order by r.code")
    List<Object[]> countDistinctStaffByRoleCode(@Param("organizationId") UUID organizationId,
                                                @Param("branchIds") Collection<UUID> branchIds);
}
