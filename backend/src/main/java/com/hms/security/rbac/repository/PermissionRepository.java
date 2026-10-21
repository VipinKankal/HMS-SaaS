package com.hms.security.rbac.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.security.rbac.entity.Permission;
public interface PermissionRepository extends JpaRepository<Permission, UUID> {

    List<Permission> findByIdIn(Collection<UUID> ids);

    List<Permission> findByCodeIn(Collection<String> codes);

    Optional<Permission> findByCode(String code);

    Page<Permission> findByModule(String module, Pageable pageable);

    Page<Permission> findByAction(String action, Pageable pageable);

    Page<Permission> findByStatus(String status, Pageable pageable);

    Page<Permission> findByModuleAndAction(String module, String action, Pageable pageable);

    Page<Permission> findByModuleAndStatus(String module, String status, Pageable pageable);

    Page<Permission> findByActionAndStatus(String action, String status, Pageable pageable);

    Page<Permission> findByModuleAndActionAndStatus(String module, String action, String status, Pageable pageable);

    List<Permission> findByStatusOrderByCodeAsc(String status);
}
