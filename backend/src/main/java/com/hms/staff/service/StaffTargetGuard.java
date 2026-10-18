package com.hms.staff.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.hms.common.exception.AuthorizationException;
import com.hms.common.security.AuthorizationService;
import com.hms.rbac.entity.Role;
import com.hms.rbac.entity.UserRole;
import com.hms.rbac.repository.RoleRepository;
import com.hms.rbac.repository.UserRoleRepository;
import com.hms.rbac.service.TenantRoleProvisioner;
import com.hms.user.entity.User;

/**
 * Guards that prevent the hospital-administrator staff surface from being used to escalate or
 * interfere with privileged accounts. Only a platform super administrator or a hospital owner
 * may act on an account that holds a privileged role.
 */
@Service
public class StaffTargetGuard {

    private static final String STATUS_ACTIVE = "ACTIVE";

    private final AuthorizationService authorizationService;
    private final UserRoleRepository userRoleRepository;
    private final RoleRepository roleRepository;

    public StaffTargetGuard(AuthorizationService authorizationService,
                            UserRoleRepository userRoleRepository,
                            RoleRepository roleRepository) {
        this.authorizationService = authorizationService;
        this.userRoleRepository = userRoleRepository;
        this.roleRepository = roleRepository;
    }

    /** Rejects access to a target account that carries a privileged role unless the caller is owner/super admin. */
    @Transactional(readOnly = true)
    public void requireNonPrivilegedTarget(User target) {
        if (authorizationService.hasRole("SUPER_ADMIN") || authorizationService.hasRole("HOSPITAL_OWNER")) {
            return;
        }
        if (hasPrivilegedRole(target.getId())) {
            throw new AuthorizationException("TARGET_PRIVILEGED_ROLE_FORBIDDEN",
                    "Privileged accounts can only be managed by a hospital owner or platform administrator");
        }
    }

    /** Prevents an administrator from acting on their own account through the staff surface. */
    public void requireNotSelf(User target) {
        if (target.getId().equals(authorizationService.currentUserId())) {
            throw new AuthorizationException("SELF_MANAGEMENT_FORBIDDEN",
                    "You cannot perform this action on your own account");
        }
    }

    @Transactional(readOnly = true)
    public boolean hasPrivilegedRole(UUID userId) {
        Set<UUID> roleIds = userRoleRepository.findByUserIdAndStatus(userId, STATUS_ACTIVE).stream()
                .map(UserRole::getRoleId).collect(Collectors.toSet());
        if (roleIds.isEmpty()) {
            return false;
        }
        return roleRepository.findByIdIn(roleIds).stream()
                .map(Role::getCode)
                .anyMatch(TenantRoleProvisioner.PRIVILEGED_ROLE_CODES::contains);
    }
}
