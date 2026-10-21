package com.hms.modules.staff.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.staff.dto.request.StaffChecklistUpdateRequest;
import com.hms.modules.staff.dto.response.StaffChecklistResponse;
import com.hms.modules.staff.dto.response.StaffProfileResponse;
import com.hms.modules.staff.entity.StaffDocumentMetadata;
import com.hms.modules.staff.entity.StaffOnboardingChecklist;
import com.hms.modules.staff.repository.StaffDocumentMetadataRepository;
import com.hms.modules.staff.repository.StaffOnboardingChecklistRepository;
import com.hms.modules.user.entity.User;
import com.hms.security.rbac.repository.UserRoleRepository;
import com.hms.modules.user.repository.UserBranchRepository;
import com.hms.modules.user.repository.UserRepository;

/**
 * Onboarding checklist. Identity-derived checkpoints (profile, role, branch, account, documents)
 * are computed from authoritative records and can never be set manually; only the orientation task
 * is a manual, audited action.
 */
@Service
public class StaffChecklistService {

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String AUDIT_MODULE = "STAFF_CHECKLIST";
    private static final String ENTITY_TYPE = "StaffOnboardingChecklist";

    private final StaffScopeService scope;
    private final StaffOnboardingChecklistRepository checklistRepository;
    private final StaffDocumentMetadataRepository documentRepository;
    private final UserRoleRepository userRoleRepository;
    private final UserBranchRepository userBranchRepository;
    private final UserRepository userRepository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public StaffChecklistService(StaffScopeService scope,
                                 StaffOnboardingChecklistRepository checklistRepository,
                                 StaffDocumentMetadataRepository documentRepository,
                                 UserRoleRepository userRoleRepository,
                                 UserBranchRepository userBranchRepository,
                                 UserRepository userRepository,
                                 AuthorizationService authorizationService,
                                 AuditService auditService) {
        this.scope = scope;
        this.checklistRepository = checklistRepository;
        this.documentRepository = documentRepository;
        this.userRoleRepository = userRoleRepository;
        this.userBranchRepository = userBranchRepository;
        this.userRepository = userRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public StaffChecklistResponse get(UUID staffId) {
        authorizationService.requirePermission("USER_VIEW");
        User staff = scope.requireStaff(staffId);
        StaffOnboardingChecklist checklist = requireChecklist(staff);
        return toResponse(staff, checklist);
    }

    @Transactional
    public StaffChecklistResponse update(UUID staffId, StaffChecklistUpdateRequest request) {
        authorizationService.requirePermission("USER_UPDATE");
        User staff = scope.requireStaff(staffId);
        StaffOnboardingChecklist checklist = requireChecklist(staff);
        Instant now = Instant.now();
        if ("ORIENTATION".equals(request.task())) {
            boolean completed = Boolean.TRUE.equals(request.completed());
            checklist.setOrientationCompleted(completed);
            checklist.setOrientationCompletedBy(completed ? authorizationService.currentUserId() : null);
            checklist.setOrientationCompletedAt(completed ? now : null);
        }
        checklist.setUpdatedAt(now);
        checklistRepository.save(checklist);
        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "STAFF_CHECKLIST_UPDATED", ENTITY_TYPE, checklist.getId())
                .withOrganization(staff.getOrganizationId()));
        return toResponse(staff, checklist);
    }

    /** Short onboarding summary embedded into the 360° staff profile. */
    @Transactional(readOnly = true)
    public StaffProfileResponse.OnboardingSummary summary(User staff) {
        StaffOnboardingChecklist checklist = checklistRepository.findByUserId(staff.getId()).orElse(null);
        StaffChecklistResponse response = toResponse(staff, checklist);
        List<StaffProfileResponse.Checkpoint> checkpoints = response.checkpoints().stream()
                .map(checkpoint -> new StaffProfileResponse.Checkpoint(
                        checkpoint.key(), checkpoint.label(), checkpoint.completed(), checkpoint.derived()))
                .toList();
        return new StaffProfileResponse.OnboardingSummary(response.completionPercent(), checkpoints);
    }

    StaffChecklistResponse toResponse(User staff, StaffOnboardingChecklist checklist) {
        boolean profileCreated = checklist != null && Boolean.TRUE.equals(checklist.getProfileCreated());
        boolean roleAssigned = !userRoleRepository.findByUserIdAndStatus(staff.getId(), STATUS_ACTIVE).isEmpty();
        boolean branchAssigned = !userBranchRepository.findByUserIdAndStatus(staff.getId(), STATUS_ACTIVE).isEmpty();
        boolean invitationAccepted = checklist != null && Boolean.TRUE.equals(checklist.getInvitationAccepted());
        boolean accountActivated = STATUS_ACTIVE.equals(staff.getAccountStatus());
        boolean documentsVerified = documentsVerified(staff.getId());
        boolean orientationCompleted = checklist != null && Boolean.TRUE.equals(checklist.getOrientationCompleted());
        Instant orientationAt = checklist == null ? null : checklist.getOrientationCompletedAt();

        List<StaffChecklistResponse.Checkpoint> checkpoints = new ArrayList<>();
        checkpoints.add(new StaffChecklistResponse.Checkpoint("PROFILE_CREATED", "Profile created",
                profileCreated || staff.getId() != null, true, staff.getCreatedAt()));
        checkpoints.add(new StaffChecklistResponse.Checkpoint("ROLE_ASSIGNED", "Role assigned",
                roleAssigned, true, null));
        checkpoints.add(new StaffChecklistResponse.Checkpoint("BRANCH_ASSIGNED", "Branch assigned",
                branchAssigned, true, null));
        checkpoints.add(new StaffChecklistResponse.Checkpoint("INVITATION_ACCEPTED", "Invitation accepted",
                invitationAccepted, false, null));
        checkpoints.add(new StaffChecklistResponse.Checkpoint("ACCOUNT_ACTIVATED", "Login account activated",
                accountActivated, true, null));
        checkpoints.add(new StaffChecklistResponse.Checkpoint("DOCUMENTS_VERIFIED", "Documents verified",
                documentsVerified, true, null));
        checkpoints.add(new StaffChecklistResponse.Checkpoint("ORIENTATION_COMPLETED", "Orientation completed",
                orientationCompleted, false, orientationAt));

        long completed = checkpoints.stream().filter(checkpoint -> checkpoint.completed()).count();
        int percent = (int) Math.round(completed * 100.0 / checkpoints.size());

        return new StaffChecklistResponse(
                staff.getId(),
                staff.getOrganizationId(),
                checklist == null ? null : checklist.getBranchId(),
                percent,
                checkpoints,
                checklist == null ? Instant.now() : checklist.getUpdatedAt());
    }

    private boolean documentsVerified(UUID staffId) {
        return documentRepository.findByUserIdAndVerificationStatus(
                staffId, StaffDocumentMetadata.VERIFICATION_VERIFIED).size() > 0;
    }

    private StaffOnboardingChecklist requireChecklist(User staff) {
        return checklistRepository.findByUserId(staff.getId()).orElseGet(() -> {
            Instant now = Instant.now();
            StaffOnboardingChecklist checklist = new StaffOnboardingChecklist();
            checklist.setOrganizationId(staff.getOrganizationId());
            UUID branchId = scope.callerBranchIds().stream().findFirst().orElse(null);
            checklist.setBranchId(branchId);
            checklist.setUserId(staff.getId());
            checklist.setProfileCreated(true);
            checklist.setRoleAssigned(true);
            checklist.setInvitationAccepted(false);
            checklist.setAccountActivated(false);
            checklist.setDocumentsVerified(false);
            checklist.setOrientationCompleted(false);
            checklist.setCreatedAt(now);
            checklist.setUpdatedAt(now);
            return checklistRepository.save(checklist);
        });
    }

    User requireUser(UUID staffId) {
        return userRepository.findById(staffId).orElseThrow(() ->
                new ResourceNotFoundException("USER_NOT_FOUND", "User not found"));
    }
}
