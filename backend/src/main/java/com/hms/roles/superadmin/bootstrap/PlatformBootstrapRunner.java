package com.hms.roles.superadmin.bootstrap;

import java.time.Instant;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.hms.roles.superadmin.company.entity.Company;
import com.hms.roles.superadmin.company.repository.CompanyRepository;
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

    private final CompanyRepository companies;
    private final RoleRepository roles;
    private final UserRepository users;
    private final UserRoleRepository userRoles;
    private final UserService userService;
    private final boolean enabled;
    private final String companyName;
    private final String companyCode;
    private final String companyEmail;
    private final String adminEmail;
    private final String adminPassword;
    private final String adminFirstName;
    private final String adminLastName;

    public PlatformBootstrapRunner(CompanyRepository companies, RoleRepository roles, UserRepository users,
                                   UserRoleRepository userRoles, UserService userService,
                                   @Value("${hms.bootstrap.super-admin.enabled:false}") boolean enabled,
                                   @Value("${hms.bootstrap.company.name:}") String companyName,
                                   @Value("${hms.bootstrap.company.code:}") String companyCode,
                                   @Value("${hms.bootstrap.company.email:}") String companyEmail,
                                   @Value("${hms.bootstrap.super-admin.email:}") String adminEmail,
                                   @Value("${hms.bootstrap.super-admin.password:}") String adminPassword,
                                   @Value("${hms.bootstrap.super-admin.first-name:Platform}") String adminFirstName,
                                   @Value("${hms.bootstrap.super-admin.last-name:Administrator}") String adminLastName) {
        this.companies = companies; this.roles = roles; this.users = users; this.userRoles = userRoles;
        this.userService = userService; this.enabled = enabled; this.companyName = companyName;
        this.companyCode = companyCode; this.companyEmail = companyEmail; this.adminEmail = adminEmail;
        this.adminPassword = adminPassword; this.adminFirstName = adminFirstName; this.adminLastName = adminLastName;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!enabled) return;
        require(companyName, "HMS_BOOTSTRAP_COMPANY_NAME");
        require(companyCode, "HMS_BOOTSTRAP_COMPANY_CODE");
        require(companyEmail, "HMS_BOOTSTRAP_COMPANY_EMAIL");
        require(adminEmail, "HMS_BOOTSTRAP_SUPER_ADMIN_EMAIL");
        requireBootstrapPassword(adminPassword);

        Company company = companies.findByCode(companyCode.trim()).orElseGet(this::createCompany);
        Role role = roles.findByCompanyIdAndOrganizationIdIsNullAndCode(company.getId(), "SUPER_ADMIN")
                .orElseGet(() -> createSuperAdminRole(company));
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

    private Company createCompany() {
        Company company = new Company();
        company.setName(companyName.trim()); company.setLegalName(companyName.trim()); company.setCode(companyCode.trim());
        company.setEmail(companyEmail.trim().toLowerCase(Locale.ROOT)); company.setTimezone("Asia/Kolkata");
        company.setCurrencyCode("INR"); company.setStatus("ACTIVE");
        return companies.save(company);
    }

    private Role createSuperAdminRole(Company company) {
        Role role = new Role();
        role.setCompanyId(company.getId()); role.setCode("SUPER_ADMIN"); role.setName("Super Administrator");
        role.setDescription("Platform-level system administrator"); role.setScopeType("COMPANY");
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
