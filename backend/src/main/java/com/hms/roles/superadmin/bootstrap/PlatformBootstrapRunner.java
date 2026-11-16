package com.hms.roles.superadmin.bootstrap;

import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.hms.security.rbac.entity.Role;
import com.hms.security.rbac.entity.UserRole;
import com.hms.security.rbac.repository.RoleRepository;
import com.hms.security.rbac.repository.UserRoleRepository;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.repository.UserRepository;
import com.hms.modules.user.service.UserService;

/**
 * One-time deployment bootstrap. It is deliberately configuration-only: there
 * is no HTTP endpoint for creating a platform super administrator.
 */
@Component
public class PlatformBootstrapRunner implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(PlatformBootstrapRunner.class);

    private final RoleRepository roles;
    private final UserRepository users;
    private final UserRoleRepository userRoles;
    private final UserService userService;
    private final boolean enabled;
    private final String adminEmail;
    private final String adminPassword;
    private final String adminFirstName;
    private final String adminLastName;

    public PlatformBootstrapRunner(RoleRepository roles, UserRepository users,
                                   UserRoleRepository userRoles, UserService userService,
                                   @Value("${hms.bootstrap.super-admin.enabled:false}") boolean enabled,
                                   @Value("${hms.bootstrap.super-admin.email:}") String adminEmail,
                                   @Value("${hms.bootstrap.super-admin.password:}") String adminPassword,
                                   @Value("${hms.bootstrap.super-admin.first-name:Platform}") String adminFirstName,
                                   @Value("${hms.bootstrap.super-admin.last-name:Administrator}") String adminLastName) {
        this.roles = roles; this.users = users; this.userRoles = userRoles; this.userService = userService;
        this.enabled = enabled; this.adminEmail = adminEmail; this.adminPassword = adminPassword;
        this.adminFirstName = adminFirstName; this.adminLastName = adminLastName;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!enabled) return;
        require(adminEmail, "HMS_BOOTSTRAP_SUPER_ADMIN_EMAIL");
        requireBootstrapPassword(adminPassword);

        Role role = roles.findFirstByOrganizationIdIsNullAndCode("SUPER_ADMIN")
                .orElseGet(() -> createSuperAdminRole());
        User user = users.findFirstByEmailIgnoreCaseAndOrganizationIdIsNull(UserService.normalizeEmail(adminEmail))
                .orElseGet(() -> userService.createPlatformUser(adminFirstName.trim(), adminLastName.trim(), adminEmail, adminPassword));
        if (!userRoles.existsByUserIdAndRoleIdAndStatus(user.getId(), role.getId(), "ACTIVE")) {
            UserRole assignment = new UserRole();
            assignment.setUserId(user.getId()); assignment.setRoleId(role.getId()); assignment.setOrganizationId(null);
            assignment.setStatus("ACTIVE"); assignment.setAssignedAt(Instant.now()); assignment.setAssignedBy(user.getId());
            userRoles.save(assignment);
        }
        log.info("Platform bootstrap account is ready for the configured email");
    }

    private Role createSuperAdminRole() {
        Role role = new Role();
        role.setCode("SUPER_ADMIN"); role.setName("Super Administrator");
        role.setDescription("Platform-level system administrator"); role.setScopeType("PLATFORM");
        role.setSystemRole(true); role.setStatus("ACTIVE"); role.setCreatedAt(Instant.now()); role.setUpdatedAt(Instant.now());
        return roles.save(role);
    }

    private static void require(String value, String variable) {
        if (value == null || value.isBlank()) throw new IllegalStateException(variable + " is required when bootstrap is enabled");
    }

    private static void requireBootstrapPassword(String value) {
        if (value == null || value.length() < 12 || value.isBlank()
                || value.equalsIgnoreCase("password") || value.equalsIgnoreCase("vishu@123")) {
            throw new IllegalStateException("HMS_BOOTSTRAP_SUPER_ADMIN_PASSWORD must be an explicit strong secret");
        }
    }
}
