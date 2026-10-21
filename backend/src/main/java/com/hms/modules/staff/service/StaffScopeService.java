package com.hms.modules.staff.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

import com.hms.modules.branch.entity.Branch;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.repository.UserBranchRepository;
import com.hms.modules.user.repository.UserRepository;

/**
 * Central branch-scope resolution for the HOSPITAL_ADMIN staff-management surface.
 *
 * <p>The tenant/organization and the assigned branch are always derived from the trusted
 * authenticated context and the server-side membership records; client-supplied organization or
 * branch identifiers are never treated as authorization. Hospital administrators are confined to
 * their assigned branches, while owners and platform administrators may act across all branches
 * of the organization.</p>
 */
@Service
public class StaffScopeService {

    private static final String STATUS_ACTIVE = "ACTIVE";

    private final AuthorizationService authorizationService;
    private final UserRepository userRepository;
    private final UserBranchRepository userBranchRepository;
    private final BranchRepository branchRepository;

    public StaffScopeService(AuthorizationService authorizationService,
                             UserRepository userRepository,
                             UserBranchRepository userBranchRepository,
                             BranchRepository branchRepository) {
        this.authorizationService = authorizationService;
        this.userRepository = userRepository;
        this.userBranchRepository = userBranchRepository;
        this.branchRepository = branchRepository;
    }

    /** True when the caller is a branch-scoped hospital administrator (not owner or platform admin). */
    public boolean isHospitalAdministrator() {
        return authorizationService.hasRole("HOSPITAL_ADMIN")
                && !authorizationService.hasRole("HOSPITAL_OWNER")
                && !authorizationService.hasRole("SUPER_ADMIN")
                && !authorizationService.hasRole("COMPANY_ADMIN");
    }

    public UUID organizationId() {
        return authorizationService.requireOrganizationId();
    }

    public Set<UUID> callerBranchIds() {
        return userBranchRepository
                .findByUserIdAndStatus(authorizationService.currentUserId(), STATUS_ACTIVE)
.stream().map(userBranch -> userBranch.getBranchId()).collect(java.util.stream.Collectors.toSet());
    }

    /**
     * The set of branches the caller may operate on: their assigned branches when they are a
     * hospital administrator, or every active branch of the organization otherwise.
     */
    @Transactional(readOnly = true)
    public Set<UUID> scopedBranchIds() {
        UUID organizationId = organizationId();
        if (isHospitalAdministrator()) {
            Set<UUID> scoped = callerBranchIds();
            if (scoped.isEmpty()) {
                throw new AuthorizationException("BRANCH_ACCESS_DENIED", "Branch access denied");
            }
            return scoped;
        }
        Set<UUID> branchIds = new LinkedHashSet<>();
        for (Branch branch : branchRepository.findByOrganizationIdAndStatusOrderByNameAsc(organizationId, STATUS_ACTIVE)) {
            branchIds.add(branch.getId());
        }
        return branchIds;
    }

    @Transactional(readOnly = true)
    public boolean branchInScope(UUID branchId) {
        return branchId != null && scopedBranchIds().contains(branchId);
    }

    public void requireBranchInScope(UUID branchId) {
        if (!branchInScope(branchId)) {
            throw new AuthorizationException("BRANCH_ACCESS_DENIED", "Branch access denied");
        }
    }

    @Transactional(readOnly = true)
    public User requireStaff(UUID userId) {
        User user = userRepository.findById(userId).orElseThrow(() ->
                new ResourceNotFoundException("USER_NOT_FOUND", "User not found"));
        requireStaffInScope(user);
        return user;
    }

    public void requireStaffInScope(User user) {
        authorizationService.requireOrganizationMatch(user.getOrganizationId());
        if (!isHospitalAdministrator()) {
            return;
        }
        Set<UUID> scopedBranches = callerBranchIds();
        if (scopedBranches.isEmpty()) {
            throw new AuthorizationException("BRANCH_ACCESS_DENIED", "Branch access denied");
        }
        boolean inScope = userBranchRepository.findByUserIdAndStatus(user.getId(), STATUS_ACTIVE)
                .stream().anyMatch(assignment -> scopedBranches.contains(assignment.getBranchId()));
        if (!inScope) {
            throw new AuthorizationException("BRANCH_ACCESS_DENIED", "Branch access denied");
        }
    }
}
