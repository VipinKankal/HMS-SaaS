package com.hms.auth.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.hms.branch.entity.Branch;
import com.hms.branch.repository.BranchRepository;
import com.hms.common.exception.UnauthorizedException;
import com.hms.organization.entity.Organization;
import com.hms.organization.repository.OrganizationRepository;
import com.hms.rbac.entity.Permission;
import com.hms.rbac.entity.Role;
import com.hms.rbac.entity.RolePermission;
import com.hms.rbac.repository.PermissionRepository;
import com.hms.rbac.repository.RolePermissionRepository;
import com.hms.rbac.repository.RoleRepository;
import com.hms.rbac.repository.UserRoleRepository;
import com.hms.subscription.entity.Feature;
import com.hms.subscription.entity.PlanFeature;
import com.hms.subscription.entity.Subscription;
import com.hms.subscription.repository.FeatureRepository;
import com.hms.subscription.repository.PlanFeatureRepository;
import com.hms.subscription.repository.SubscriptionRepository;
import com.hms.subscription.security.SubscriptionAccessPolicy;
import com.hms.user.entity.User;
import com.hms.user.entity.UserBranch;
import com.hms.user.repository.UserBranchRepository;
/**
 * Resolves the trusted access context (roles, permissions, branches, features) for a user.
 */
@Service
public class AccessContextService {

    static final String STATUS_ACTIVE = "ACTIVE";

    private final OrganizationRepository organizationRepository;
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
        if (!STATUS_ACTIVE.equals(user.getStatus()) || user.getOrganizationId() == null) throw invalidContext();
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
        Set<String> features = branchId == null ? Set.of() : resolveFeatures(branchId);
        return new UserAccessContext(user, organization, companyId, branchId, roles, permissions, branches, features);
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

    private Set<String> resolveFeatures(UUID branchId) {
        Optional<Subscription> subscription = subscriptionRepository.findFirstByBranchIdAndStatusIn(
                branchId, List.of("TRIAL", "ACTIVE"));
        if (subscription.isEmpty() || !SubscriptionAccessPolicy.isCurrent(subscription.get(), java.time.Instant.now())) {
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
        return branchId == null ? Set.of() : resolveFeatures(branchId);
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
