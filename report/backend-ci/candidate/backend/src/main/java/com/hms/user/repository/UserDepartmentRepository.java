package com.hms.modules.user.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.user.entity.UserDepartment;
public interface UserDepartmentRepository extends JpaRepository<UserDepartment, UUID> {

    List<UserDepartment> findByUserIdAndStatus(UUID userId, String status);

    List<UserDepartment> findByUserId(UUID userId);

    boolean existsByUserIdAndDepartmentIdAndStatus(UUID userId, UUID departmentId, String status);

    Optional<UserDepartment> findFirstByUserIdAndDepartmentId(UUID userId, UUID departmentId);
}