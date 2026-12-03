package com.hms.modules.branch.service;

import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.hms.modules.branch.entity.Branch;
import com.hms.modules.branch.repository.*;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.modules.onboarding.repository.BranchOnboardingRepository;
import com.hms.roles.superadmin.plans.repository.PlanRepository;
import com.hms.modules.user.repository.UserBranchRepository;
import com.hms.security.AuthorizationService;
import com.hms.common.exception.*;

/** Safe foundation: current storage cannot prove exact invitation delivery. */
@Service
public class BranchSetupCompletionService {
    public static final List<String> LABELS = List.of("Branch Structure", "Register Branch",
            "Subscription Selection", "Owner Invitation", "Branch Setup Completed");
    public record Step(int number, String label, String state, String requirement) {}
    public record Setup(UUID branchId, String setupStatus, String expectedRevision,
                        String deliveryState, String recipientRole, List<Step> steps, List<String> unmetRequirements) {}
    private final BranchRepository branches;
    private final BranchSettingRepository settings;
    private final OrganizationRepository organizations;
    private final BranchOnboardingRepository onboarding;
    private final PlanRepository plans;
    private final UserBranchRepository assignments;
    private final AuthorizationService auth;

    public BranchSetupCompletionService(BranchRepository branches, BranchSettingRepository settings,
            OrganizationRepository organizations, BranchOnboardingRepository onboarding,
            PlanRepository plans, UserBranchRepository assignments, AuthorizationService auth) {
        this.branches=branches; this.settings=settings; this.organizations=organizations;
        this.onboarding=onboarding; this.plans=plans; this.assignments=assignments; this.auth=auth;
    }

    @Transactional(readOnly = true)
    public Setup get(UUID id) { return evaluate(requireAuthorized(id)); }

    @Transactional
    public Setup complete(UUID id, String revision, String key) {
        // Authorization is deliberately re-evaluated on every attempt, including completed branches.
        Branch branch = requireAuthorized(id);
        if (key == null || !key.matches("[A-Za-z0-9._:-]{1,128}"))
            throw new BusinessValidationException("INVALID_IDEMPOTENCY_KEY", "A valid Idempotency-Key is required");
        Setup current = evaluate(branch);
        if (!Objects.equals(revision, current.expectedRevision()))
            throw new ConflictException("BRANCH_SETUP_STALE", "Branch setup changed. Reload before completing.");
        // No successful new transition is enabled until immutable provider evidence is available.
        // No writes on pending or completed replay: repeated attempts cannot duplicate side effects.
        return current;
    }

    private Branch requireAuthorized(UUID id) {
        auth.requirePermission("BRANCH_VIEW");
        Branch branch = branches.findById(id).orElseThrow(() ->
                new ResourceNotFoundException("BRANCH_NOT_FOUND", "Branch not found"));
        if (!auth.hasRole("SUPER_ADMIN")) {
            auth.requireRole("HOSPITAL_OWNER");
            auth.requireOrganizationMatch(branch.getOrganization().getId());
            var membership = assignments.findFirstByUserIdAndBranchId(auth.currentUserId(), id)
                    .filter(a -> branch.getOrganization().getId().equals(a.getOrganizationId()))
                    .filter(a -> Set.of("ACTIVE", "MANAGEMENT_ONLY").contains(Objects.toString(a.getStatus(), "")));
            if (membership.isEmpty()) throw new AuthorizationException("BRANCH_MANAGEMENT_ASSIGNMENT_REQUIRED",
                    "An explicit management assignment is required for this branch");
        }
        return branch;
    }

    private Setup evaluate(Branch branch) {
        if (!Set.of(Branch.SETUP_PENDING, Branch.SETUP_COMPLETED).contains(
                Objects.toString(branch.getSetupStatus(), "")))
            throw new BusinessValidationException("BRANCH_SETUP_STATUS_INVALID", "Persisted branch setup status is invalid");
        UUID org = branch.getOrganization().getId();
        boolean organizationValid = organizations.findById(org).filter(o -> "ACTIVE".equals(o.getStatus())).isPresent();
        long mains = branches.findByOrganizationIdOrderByNameAsc(org).stream()
                .filter(candidate -> candidate.isMainBranch()).count();
        boolean structure = organizationValid && mains == 1 && text(branch.getName()) && text(branch.getAddressLine1())
                && text(branch.getCity()) && text(branch.getState()) && text(branch.getPostalCode());
        boolean registration = text(branch.getCode()) && text(branch.getPhone()) && text(branch.getEmail())
                && settings.findByBranchId(branch.getId()).isPresent();
        var record = onboarding.findFirstByBranchIdAndStatusNotOrderByCreatedAtDesc(branch.getId(), "CANCELLED")
                .filter(o -> org.equals(o.getOrganizationId()));
        boolean plan = record.flatMap(o -> Optional.ofNullable(o.getPlanId())).flatMap(plans::findById)
                .filter(p -> "ACTIVE".equals(p.getStatus()))
                .filter(p -> p.getBranchId() == null || branch.getId().equals(p.getBranchId())).isPresent();
        List<Step> steps = List.of(step(1, structure, "BRANCH_STRUCTURE_REQUIRED"),
                step(2, registration, "BRANCH_REGISTRATION_REQUIRED"), step(3, plan, "SUBSCRIPTION_SELECTION_REQUIRED"),
                step(4, false, "EXACT_INVITATION_PROVIDER_EVIDENCE_UNAVAILABLE"),
                step(5, false, "VALIDATED_SETUP_COMPLETION_REQUIRED"));
        String input = branch.getId()+"|"+org+"|"+branch.isMainBranch()+"|"+branch.getSetupStatus()+"|"
                +branch.getUpdatedAt()+"|"+record.map(o -> Objects.toString(o.getPlanId())+o.getUpdatedAt()).orElse("")+"|"+steps;
        try {
            String revision = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(input.getBytes(StandardCharsets.UTF_8)));
            return new Setup(branch.getId(), branch.getSetupStatus(), revision, "NOT_VERIFIED",
                    branch.isMainBranch() ? "HOSPITAL_OWNER" : "HOSPITAL_ADMIN", steps,
                    steps.stream().map(step -> step.requirement()).filter(Objects::nonNull).toList());
        } catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
    private static boolean text(String s) { return s != null && !s.isBlank(); }
    private static Step step(int n, boolean valid, String requirement) {
        return new Step(n, LABELS.get(n-1), valid ? "VALIDATED" : "PENDING", valid ? null : requirement);
    }
}
