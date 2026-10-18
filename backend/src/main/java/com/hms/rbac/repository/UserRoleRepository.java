package com.hms.rbac.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.rbac.entity.UserRole;
public interface UserRoleRepository extends JpaRepository<UserRole, UUID> {

    List<UserRole> findByUserIdAndStatus(UUID userId, String status);

    List<UserRole> findByUserIdInAndStatus(Collection<UUID> userIds, String status);

    List<UserRole> findByUserId(UUID userId);

    List<UserRole> findByRoleId(UUID roleId);

    boolean existsByUserIdAndRoleIdAndStatus(UUID userId, UUID roleId, String status);

    Optional<UserRole> findFirstByUserIdAndRoleIdAndStatus(UUID userId, UUID roleId, String status);

    boolean existsByRoleId(UUID roleId);
}
