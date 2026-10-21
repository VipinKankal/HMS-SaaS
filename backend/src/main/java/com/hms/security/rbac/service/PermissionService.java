package com.hms.security.rbac.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.hms.common.pagination.PropertyPaths;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.rbac.entity.Permission;
import com.hms.security.rbac.mapper.PermissionMapper;
import com.hms.security.rbac.PermissionResponse;
import com.hms.security.rbac.repository.PermissionRepository;
/**
 * Read-only permission catalog.
 */
@Service
public class PermissionService {

    private final PermissionRepository permissionRepository;

    public PermissionService(PermissionRepository permissionRepository) {
        this.permissionRepository = permissionRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<PermissionResponse> list(String module, String action, String status, int page, int size) {
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, PropertyPaths.path(Permission::getCode)));
        boolean hasModule = module != null && !module.isBlank();
        boolean hasAction = action != null && !action.isBlank();
        boolean hasStatus = status != null && !status.isBlank();
        Page<Permission> results;
        if (hasModule && hasAction && hasStatus) {
            results = permissionRepository.findByModuleAndActionAndStatus(module, action, status, pageable);
        } else if (hasModule && hasAction) {
            results = permissionRepository.findByModuleAndAction(module, action, pageable);
        } else if (hasModule && hasStatus) {
            results = permissionRepository.findByModuleAndStatus(module, status, pageable);
        } else if (hasAction && hasStatus) {
            results = permissionRepository.findByActionAndStatus(action, status, pageable);
        } else if (hasModule) {
            results = permissionRepository.findByModule(module, pageable);
        } else if (hasAction) {
            results = permissionRepository.findByAction(action, pageable);
        } else if (hasStatus) {
            results = permissionRepository.findByStatus(status, pageable);
        } else {
            results = permissionRepository.findAll(pageable);
        }
        return PageResponse.from(results, PermissionMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public PermissionResponse get(UUID permissionId) {
        Permission permission = permissionRepository.findById(permissionId).orElseThrow(() ->
                new ResourceNotFoundException("PERMISSION_NOT_FOUND", "Permission not found"));
        return PermissionMapper.toResponse(permission);
    }
}
