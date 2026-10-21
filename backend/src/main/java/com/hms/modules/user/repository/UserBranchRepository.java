package com.hms.modules.user.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.user.entity.UserBranch;
public interface UserBranchRepository extends JpaRepository<UserBranch, UUID> {

    List<UserBranch> findByUserIdAndStatus(UUID userId, String status);

    List<UserBranch> findByUserIdInAndStatus(Collection<UUID> userIds, String status);

    List<UserBranch> findByUserId(UUID userId);

    boolean existsByUserIdAndBranchIdAndStatus(UUID userId, UUID branchId, String status);

    Optional<UserBranch> findFirstByUserIdAndBranchId(UUID userId, UUID branchId);
}
