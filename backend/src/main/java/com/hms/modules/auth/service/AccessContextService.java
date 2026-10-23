package com.hms.modules.auth.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.hms.modules.branch.entity.Branch;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.roles.superadmin.company.repository.CompanyRepository;
import com.hms.common.exception.UnauthorizedException;
import com.hms.modules.organization.entity.Organization;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.security.rbac.entity.Permission;
import com.hms.security.rbac.entity.Role;
import com.hms.security.rbac.entity.RolePermission;
import com.hms.security.rbac.entity.UserRole;
import com.hms.security.rbac.repository.PermissionRepository;
import com.hms.security.rbac.repository.RolePermissionRepository;
import com.hms.security.rbac.repository.RoleRepository;
import com.hms.security.rbac.repository.UserRoleRepository;
import com.hms.roles.superadmin.features.entity.Feature;
import com.hms.roles.superadmin.plans.entity.PlanFeature;
import com.hms.modules.subscription.entity.Subscription;
import com.hms.roles.superadmin.features.repository.FeatureRepository;
import com.hms.roles.superadmin.plans.repository.PlanFeatureRepository;
import com.hms.modules.subscription.repository.SubscriptionRepository;
import com.hms.modules.subscription.security.SubscriptionAccessPolicy;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.entity.UserBranch;
import com.hms.modules.user.repository.UserBranchRepository;
/**
 * Resolves the trusted access context (roles, permissions, branches, features) for a user.
 */
@Service
public class AccessContextService {

    static final String STATUS_ACTIVE = "ACTIVE";

    private final OrganizationRepository organizationRepository;
    private final CompanyRepository companyRepository;
    private final UserRoleRepository userRoleRepository;
    private final RoleRepository roleRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final PermissionRepository permissionRepository;
    private final UserBranchRepository userBranchRepository;
    private final BranchRepository branchRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final PlanFeatureRepository planFeatureRepository;
    private final FeatureRepository featureRepository;

    public AccessContextService(OrganizationRepository organizationRepository,
                                CompanyRepository companyRepository,
                                UserRoleRepository userRoleRepository,
                                RoleRepository roleRepository,
                                RolePermissionRepository rolePermissionRepository,
                                PermissionRepository permissionRepository,
                                UserBranchRepository userBranchRepository,
                                BranchRepository branchRepository,
                                SubscriptionRepository subscriptionRepository,
                                PlanFeatureRepository planFeatureRepository,
                                FeatureRepository featureRepository) {
        this.organizationRepository = organizationRepository;
        this.companyRepository = companyRepository;
        this.userRoleRepository = userRoleRepository;
        this.roleRepository = roleRepository;
        this.rolePermissionRepository = rolePermissionRepository;
        this.permissionRepository = permissionRepository;
        this.userBranchRepository = userBranchRepository;
        this.branchRepository = branchRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.planFeatureRepository = planFeatureRepository;
        this.featureRepository = featureRepository;
    }

    @Transactional(readOnly = true, noRollbackFor = UnauthorizedException.class)
    public UserAccessContext resolve(User user) {
        return resolve(user, null);
    }

    @Transactional(readOnly = true, noRollbackFor = UnauthorizedException.class)
    public UserAccessContext resolve(User user, UUID selectedBranchId) {
        if (!STATUS_ACTIVE.equals(user.getStatus())) throw invalidContext();
        if (user.getOrganizationId() == null) return resolvePlatformUser(user, selectedBranchId);
        Organization organization = organizationRepository.findById(user.getOrganizationId())
                .orElseThrow(AccessContextService::invalidContext);
        if (!STATUS_ACTIVE.equals(organization.getStatus()) || organization.getCompany() == null
                || !STATUS_ACTIVE.equals(organization.getCompany().getStatus())) throw invalidContext();
        UUID companyId = organization.getCompany().getId();
        List<Branch> branches = resolveBranches(user);
        UUID branchId = selectedBranchId == null
                ? (branches.isEmpty() ? null : branches.get(0).getId()) : selectedBranchId;
        if (branchId != null && branches.stream().noneMatch(branch -> branchId.equals(branch.getId()))) throw invalidContext();
        Set<UUID> assignedRoleIds = new LinkedHashSet<>();
        userRoleRepository.findByUserIdAndStatus(user.getId(), STATUS_ACTIVE).stream()
                .filter(assignment -> user.getOrganizationId().equals(assignment.getOrganizationId()))
                .filter(assignment -> assignment.getBranchId() == null || assignment.getBranchId().equals(branchId))
                .forEach(assignment -> assignedRoleIds.add(assignment.getRoleId()));
        List<Role> activeRoles = assignedRoleIds.isEmpty() ? List.of() : roleRepository.findByIdIn(assignedRoleIds).stream()
                .filter(role -> STATUS_ACTIVE.equals(role.getStatus()))
                .filter(role -> role.getCompanyId() == null || companyId.equals(role.getCompanyId()))
                .filter(role -> role.getOrganizationId() == null || user.getOrganizationId().equals(role.getOrganizationId()))
                .filter(role -> !"PATIENT".equals(role.getCode())).toList();
        Set<String> roles = new LinkedHashSet<>();
        Set<UUID> activeRoleIds = new LinkedHashSet<>();
        activeRoles.forEach(role -> { roles.add(role.getCode()); activeRoleIds.add(role.getId()); });
        Set<String> permissions = permissionsForRoleIds(activeRoleIds);
        Set<String> features = branchId == null ? Set.of() : resolveFeatures(user.getOrganizationId(), branchId);
        return new UserAccessContext(user, organization, companyId, branchId, roles, permissions, branches, features);
    }

    private UserAccessContext resolvePlatformUser(User user, UUID selectedBranchId) {
        if (selectedBranchId != null) throw invalidContext();
        List<UserRole> assignments = userRoleRepository.findByUserIdAndStatus(user.getId(), STATUS_ACTIVE).stream()
                .filter(assignment -> assignment.getOrganizationId() == null && assignment.getBranchId() == null)
                .toList();
        if (assignments.isEmpty()) throw invalidContext();
        Set<UUID> roleIds = new LinkedHashSet<>();
        assignments.forEach(assignment -> roleIds.add(assignment.getRoleId()));
        List<Role> roles = roleRepository.findByIdIn(roleIds).stream()
                .filter(role -> STATUS_ACTIVE.equals(role.getStatus()))
                .filter(role -> role.getOrganizationId() == null)
                .filter(role -> !"PATIENT".equals(role.getCode()))
                .toList();
        if (roles.isEmpty()) throw invalidContext();
        Set<UUID> companyIds = new LinkedHashSet<>();
        roles.forEach(role -> { if (role.getCompanyId() != null) companyIds.add(role.getCompanyId()); });
        if (companyIds.size() != 1) throw invalidContext();
        UUID companyId = companyIds.iterator().next();
        if (companyRepository.findById(companyId).filter(company -> STATUS_ACTIVE.equals(company.getStatus())).isEmpty()) {
            throw invalidContext();
        }
        Set<String> roleCodes = new LinkedHashSet<>();
        Set<UUID> activeRoleIds = new LinkedHashSet<>();
        roles.forEach(role -> { roleCodes.add(role.getCode()); activeRoleIds.add(role.getId()); });
        return new UserAccessContext(user, null, companyId, null, roleCodes,
                permissionsForRoleIds(activeRoleIds), List.of(), Set.of());
    }

    private static UnauthorizedException invalidContext() {
        return new UnauthorizedException("AUTH_CONTEXT_INVALID", "Account access is no longer available");
    }

    private Set<String> permissionsForRoleIds(Set<UUID> roleIds) {
        if (roleIds.isEmpty()) {
            return Set.of();
        }
        List<RolePermission> rolePermissions = rolePermissionRepository.findByRoleIdIn(roleIds);
        if (rolePermissions.isEmpty()) {
            return Set.of();
        }
        Set<UUID> permissionIds = new LinkedHashSet<>();
        rolePermissions.forEach(rolePermission -> permissionIds.add(rolePermission.getPermissionId()));
        List<Permission> permissions = permissionRepository.findByIdIn(permissionIds);
        Set<String> codes = new LinkedHashSet<>();
        for (Permission permission : permissions) {
            if (STATUS_ACTIVE.equals(permission.getStatus())) {
                codes.add(permission.getCode());
            }
        }
        return codes;
    }

    private List<Branch> resolveBranches(User user) {
        List<UserBranch> assignments = userBranchRepository.findByUserIdAndStatus(user.getId(), STATUS_ACTIVE);
        if (assignments.isEmpty()) {
            return List.of();
        }
        Set<UUID> branchIds = new LinkedHashSet<>();
        assignments.stream().filter(assignment -> user.getOrganizationId().equals(assignment.getOrganizationId()))
                .forEach(assignment -> branchIds.add(assignment.getBranchId()));
        List<Branch> branches = new ArrayList<>(branchRepository.findAllById(branchIds));
        branches.removeIf(branch -> !STATUS_ACTIVE.equals(branch.getStatus()) || branch.getOrganization() == null
                || !user.getOrganizationId().equals(branch.getOrganization().getId()));
        branches.sort(Comparator.comparing(value -> value.getName(), Comparator.nullsLast((left, right) -> left.compareTo(right))));
        return branches;
    }

    private Set<String> resolveFeatures(UUID organizationId, UUID branchId) {
        List<String> statuses = List.of("TRIAL", "ACTIVE");
        java.time.Instant now = java.time.Instant.now();
        Optional<Subscription> subscription = subscriptionRepository.findFirstByBranchIdAndStatusIn(
                branchId, statuses);
        // Fall back to an organization-wide (single-branch) subscription when the branch has none.
        if (subscription.isEmpty() || !SubscriptionAccessPolicy.isCurrent(subscription.get(), now)) {
            subscription = subscriptionRepository
                    .findFirstByOrganizationIdAndBranchIdIsNullAndStatusInOrderByStartAtDesc(
                            organizationId, statuses);
        }
        if (subscription.isEmpty() || !SubscriptionAccessPolicy.isCurrent(subscription.get(), now)) {
            return Set.of();
        }
        List<PlanFeature> planFeatures = planFeatureRepository.findByPlanIdAndEnabledTrue(
                subscription.get().getPlanId());
        if (planFeatures.isEmpty()) {
            return Set.of();
        }
        Set<UUID> featureIds = new LinkedHashSet<>();
        planFeatures.forEach(planFeature -> featureIds.add(planFeature.getFeature().getId()));
        List<Feature> features = featureRepository.findByIdIn(featureIds);
        Set<String> codes = new LinkedHashSet<>();
        for (Feature feature : features) {
            if (STATUS_ACTIVE.equals(feature.getStatus())) {
                codes.add(feature.getCode());
            }
        }
        return codes;
    }

    @Transactional(readOnly = true)
    public Set<String> featuresForBranch(UUID branchId) {
        if (branchId == null) {
            return Set.of();
        }
        UUID organizationId = branchRepository.findById(branchId)
                .map(branch -> branch.getOrganization() == null ? null : branch.getOrganization().getId())
                .orElse(null);
        return organizationId == null ? Set.of() : resolveFeatures(organizationId, branchId);
    }

    @Transactional(readOnly = true)
    public Set<String> permissionsForRoles(Set<String> roleCodes) {
        if (roleCodes == null || roleCodes.isEmpty()) {
            return Set.of();
        }
        List<Role> roles = new ArrayList<>();
        for (String code : roleCodes) {
            roleRepository.findByCode(code).filter(role -> STATUS_ACTIVE.equals(role.getStatus())).ifPresent(roles::add);
        }
        Set<UUID> roleIds = new LinkedHashSet<>();
        roles.forEach(role -> roleIds.add(role.getId()));
        if (roleIds.isEmpty()) {
            return Set.of();
        }
        List<RolePermission> rolePermissions = rolePermissionRepository.findByRoleIdIn(roleIds);
        Set<UUID> permissionIds = new LinkedHashSet<>();
        rolePermissions.forEach(rolePermission -> permissionIds.add(rolePermission.getPermissionId()));
        Set<String> codes = new LinkedHashSet<>();
        for (Permission permission : permissionRepository.findByIdIn(permissionIds)) {
            if (STATUS_ACTIVE.equals(permission.getStatus())) {
                codes.add(permission.getCode());
            }
        }
        return codes;
    }

    public record UserAccessContext(
            User user,
            Organization organization,
            UUID companyId,
            UUID branchId,
            Set<String> roles,
            Set<String> permissions,
            List<Branch> branches,
            Set<String> features
    ) {
    }
}
