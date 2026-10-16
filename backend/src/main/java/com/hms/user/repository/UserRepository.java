package com.hms.user.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.user.entity.User;
public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findFirstByEmailIgnoreCase(String email);

    List<User> findTop2ByEmailIgnoreCase(String email);
    List<User> findTop2ByEmailIgnoreCaseAndOrganizationIdIsNull(String email);
    List<User> findTop2ByEmailIgnoreCaseAndOrganizationId(String email, UUID organizationId);

    Optional<User> findFirstByEmailIgnoreCaseAndOrganizationIdIsNull(String email);

    Optional<User> findFirstByEmailIgnoreCaseAndStatus(String email, String status);

    List<User> findByOrganizationIdOrderByFirstNameAsc(UUID organizationId);

    boolean existsByEmailIgnoreCaseAndOrganizationId(String email, UUID organizationId);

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
}
