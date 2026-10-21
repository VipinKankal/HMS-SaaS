package com.hms.security.rbac.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.hms.common.pagination.PropertyPaths;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.BusinessRuleException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.rbac.dto.request.RolePermissionUpdateRequest;
import com.hms.security.rbac.dto.request.RoleRequest;
import com.hms.security.rbac.dto.response.RolePermissionsResponse;
import com.hms.security.rbac.dto.response.RoleResponse;
import com.hms.security.rbac.entity.Permission;
import com.hms.security.rbac.entity.Role;
import com.hms.security.rbac.entity.RolePermission;
import com.hms.security.rbac.mapper.PermissionMapper;
import com.hms.security.rbac.mapper.RoleMapper;
import com.hms.security.rbac.PermissionResponse;
import com.hms.security.rbac.repository.PermissionRepository;
import com.hms.security.rbac.repository.RolePermissionRepository;
import com.hms.security.rbac.repository.RoleRepository;
import com.hms.security.rbac.repository.UserRoleRepository;
/**
 * Role catalog management and role-to-permission mapping.
 */
@Service
public class RoleService {

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String MODULE = "RBAC";

    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final UserRoleRepository userRoleRepository;
    private final AuditService auditService;
    private final com.hms.security.AuthorizationService authorization;

    public RoleService(RoleRepository roleRepository,
                       PermissionRepository permissionRepository,
                       RolePermissionRepository rolePermissionRepository,
                       UserRoleRepository userRoleRepository,
                       AuditService auditService, com.hms.security.AuthorizationService authorization) {
        this.roleRepository = roleRepository;
        this.permissionRepository = permissionRepository;
        this.rolePermissionRepository = rolePermissionRepository;
        this.userRoleRepository = userRoleRepository;
        this.auditService = auditService;
        this.authorization = authorization;
    }

    @Transactional(readOnly = true)
    public PageResponse<RoleResponse> list(UUID organizationId, String status, int page, int size) {
        authorization.requirePermission("ROLE_VIEW");
        if (!authorization.hasRole("SUPER_ADMIN")) {
            if (organizationId != null) authorization.requireOrganizationMatch(organizationId);
            organizationId = authorization.requireOrganizationId();
        }
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, PropertyPaths.path(Role::getName)));
        boolean hasStatus = status != null && !status.isBlank();
        Page<Role> results;
        if (organizationId != null && hasStatus) {
            results = roleRepository.findByOrganizationIdAndStatus(organizationId, status, pageable);
        } else if (organizationId != null) {
            results = roleRepository.findByOrganizationId(organizationId, pageable);
        } else if (hasStatus) {
            results = roleRepository.findByStatus(status, pageable);
        } else {
            results = roleRepository.findAll(pageable);
        }
        return PageResponse.from(results, RoleMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public RoleResponse get(UUID roleId) {
        authorization.requirePermission("ROLE_VIEW");
        return RoleMapper.toResponse(require(roleId));
    }

    @Transactional
    public RoleResponse create(RoleRequest request) {
        authorization.requirePermission("ROLE_CREATE");
        requireRequestedScope(request);
        assertCodeAvailable(request.organizationId(), request.code());
        Role entity = new Role();
        RoleMapper.apply(entity, request);
        entity.setSystemRole(false);
        if (entity.getStatus() == null || entity.getStatus().isBlank()) {
            entity.setStatus(STATUS_ACTIVE);
        }
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        Role saved;
        try {
            saved = roleRepository.save(entity);
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            saved = roleRepository
                    .findFirstByOrganizationIdAndCode(entity.getOrganizationId(), entity.getCode())
                    .orElseThrow(() -> e);
        }
        auditService.record(AuditService.AuditEntry.of(MODULE, "ROLE_CREATE", "Role", saved.getId()));
        return RoleMapper.toResponse(saved);
    }

    @Transactional
    public RoleResponse update(UUID roleId, RoleRequest request) {
        authorization.requirePermission("ROLE_UPDATE");
        requireRequestedScope(request);
        Role entity = require(roleId);
        requireMutable(entity);
        boolean identityChanged = !Objects.equals(entity.getOrganizationId(), request.organizationId())
                || !Objects.equals(entity.getCode(), request.code());
        if (identityChanged) {
            assertCodeAvailable(request.organizationId(), request.code());
        }
        RoleMapper.apply(entity, request);
        if (entity.getStatus() == null || entity.getStatus().isBlank()) {
            entity.setStatus(STATUS_ACTIVE);
        }
        entity.setUpdatedAt(Instant.now());
        Role saved = roleRepository.save(entity);
        auditService.record(AuditService.AuditEntry.of(MODULE, "ROLE_UPDATE", "Role", saved.getId()));
        return RoleMapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID roleId) {
        authorization.requirePermission("ROLE_REMOVE");
        Role entity = require(roleId);
        requireMutable(entity);
        if (userRoleRepository.existsByRoleId(roleId)) {
            throw new ConflictException("ROLE_IN_USE", "Role is assigned to users and cannot be deleted");
        }
        rolePermissionRepository.deleteByRoleId(roleId);
        rolePermissionRepository.flush();
        roleRepository.delete(entity);
        auditService.record(AuditService.AuditEntry.of(MODULE, "ROLE_DELETE", "Role", roleId));
    }

    @Transactional(readOnly = true)
    public RolePermissionsResponse permissions(UUID roleId) {
        authorization.requirePermission("ROLE_VIEW");
        Role role = require(roleId);
        List<PermissionResponse> permissions = mapPermissions(rolePermissionRepository.findByRoleId(roleId));
        return new RolePermissionsResponse(role.getId(),
                permissions.stream().map(value -> value.code()).toList(),
                permissions);
    }

    @Transactional
    public RolePermissionsResponse replacePermissions(UUID roleId, RolePermissionUpdateRequest request) {
        authorization.requirePermission("ROLE_ASSIGN");
        Role role = require(roleId);
        requireMutable(role);
        Set<String> codes = new LinkedHashSet<>();
        if (request.permissionCodes() != null) {
            for (String code : request.permissionCodes()) {
                if (code != null && !code.isBlank()) {
                    codes.add(code.trim());
                }
            }
        }
        List<Permission> resolved = codes.isEmpty()
                ? List.of()
                : permissionRepository.findByCodeIn(codes);
        if (resolved.size() != codes.size()) {
            Set<String> found = new HashSet<>();
            resolved.forEach(permission -> found.add(permission.getCode()));
            List<String> missing = codes.stream().filter(code -> !found.contains(code)).toList();
            throw new BusinessValidationException("PERMISSION_CODE_UNKNOWN",
                    "Unknown permission codes: " + missing);
        }
        if (!authorization.hasRole("SUPER_ADMIN")) {
            for (Permission permission : resolved) authorization.requirePermission(permission.getCode());
        }
        rolePermissionRepository.deleteByRoleId(role.getId());
        rolePermissionRepository.flush();
        Instant now = Instant.now();
        List<RolePermission> links = new ArrayList<>();
        for (Permission permission : resolved) {
            RolePermission link = new RolePermission();
            link.setRoleId(role.getId());
            link.setPermissionId(permission.getId());
            link.setCreatedAt(now);
            links.add(link);
        }
        rolePermissionRepository.saveAll(links);
        auditService.record(AuditService.AuditEntry.of(MODULE, "ROLE_PERMISSIONS_REPLACE", "Role", role.getId()));
        List<PermissionResponse> permissions = resolved.stream()
                .map(PermissionMapper::toResponse)
                .sorted(Comparator.comparing(value -> value.code(),
                        Comparator.nullsLast((left, right) -> left.compareTo(right))))
                .toList();
        return new RolePermissionsResponse(role.getId(),
                permissions.stream().map(value -> value.code()).toList(),
                permissions);
    }

    private List<PermissionResponse> mapPermissions(List<RolePermission> links) {
        if (links.isEmpty()) {
            return List.of();
        }
        Set<UUID> permissionIds = new LinkedHashSet<>();
        links.forEach(link -> permissionIds.add(link.getPermissionId()));
        return permissionRepository.findByIdIn(permissionIds).stream()
                .map(PermissionMapper::toResponse)
                .sorted(Comparator.comparing(value -> value.code(),
                        Comparator.nullsLast((left, right) -> left.compareTo(right))))
                .toList();
    }

    private void requireMutable(Role role) {
        if (Boolean.TRUE.equals(role.getSystemRole())) {
            throw new BusinessRuleException("ROLE_SYSTEM_IMMUTABLE", "System roles cannot be modified or deleted");
        }
    }

    private void assertCodeAvailable(UUID organizationId, String code) {
        boolean exists = organizationId == null
                ? roleRepository.existsByOrganizationIdIsNullAndCode(code)
                : roleRepository.existsByOrganizationIdAndCode(organizationId, code);
        if (exists) {
            throw new ConflictException("ROLE_CODE_EXISTS",
                    "A role with this code already exists in the organization");
        }
    }

    private Role require(UUID roleId) {
        Role role = roleRepository.findById(roleId).orElseThrow(() ->
                new ResourceNotFoundException("ROLE_NOT_FOUND", "Role not found"));
        if (!authorization.hasRole("SUPER_ADMIN")) {
            if (role.getOrganizationId() == null) authorization.requireRole("SUPER_ADMIN");
            else authorization.requireOrganizationMatch(role.getOrganizationId());
        }
        return role;
    }

    private void requireRequestedScope(RoleRequest request) {
        if (!authorization.hasRole("SUPER_ADMIN")) {
            authorization.requireOrganizationMatch(request.organizationId());
            if (request.organizationId() == null || java.util.Set.of("SUPER_ADMIN").contains(request.code())
                    || !"ORGANIZATION".equals(request.scopeType())) authorization.requireRole("SUPER_ADMIN");
        }
    }
}
