package com.hms.modules.staff.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.modules.auth.service.TenantHostResolver;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.exception.UnauthorizedException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.notification.event.NotificationEvent;
import com.hms.modules.notification.event.NotificationEventPublisher;
import com.hms.modules.organization.entity.Organization;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.security.rbac.service.TenantRoleProvisioner;
import com.hms.modules.staff.dto.request.StaffInvitationAcceptRequest;
import com.hms.modules.staff.dto.response.StaffInvitationAcceptResponse;
import com.hms.modules.staff.dto.response.StaffInvitationResponse;
import com.hms.modules.staff.dto.response.StaffInvitationValidateResponse;
import com.hms.modules.staff.entity.StaffInvitation;
import com.hms.modules.staff.mapper.StaffInvitationMapper;
import com.hms.modules.staff.repository.StaffInvitationRepository;
import com.hms.modules.staff.repository.StaffOnboardingChecklistRepository;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.repository.UserBranchRepository;
import com.hms.modules.user.repository.UserCredentialRepository;
import com.hms.modules.user.repository.UserRepository;
import com.hms.modules.user.service.UserService;
import com.hms.security.rbac.entity.Role;
import com.hms.security.rbac.entity.UserRole;
import com.hms.security.rbac.repository.RoleRepository;
import com.hms.security.rbac.repository.UserRoleRepository;

/**
 * Branch-scoped staff invitation lifecycle (create, list, resend, revoke, validate, accept).
 *
 * <p>Only the SHA-256 digest of the bearer token is persisted; the raw token is delivered to the
 * staff member through the notification pipeline. Acceptance is single-use (pessimistic row lock),
 * expiry-checked and requires an email/token match. A hospital administrator can view, resend and
 * revoke invitations but can never accept on the staff member's behalf nor see the raw token.</p>
 */
@Service
public class StaffInvitationService {

    public static final String TEMPLATE_CODE = "STAFF_INVITATION";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String CHANNEL_EMAIL = "EMAIL";
    private static final String TOKEN_PLACEHOLDER = "__TOKEN__";
    private static final String AUDIT_MODULE = "STAFF_INVITATION";
    private static final String ENTITY_TYPE = "StaffInvitation";
    private static final int MAX_RESENDS = 10;
    private static final Duration MIN_RESEND_INTERVAL = Duration.ofSeconds(30);

    private final StaffInvitationRepository repository;
    private final StaffOnboardingChecklistRepository checklistRepository;
    private final OrganizationRepository organizationRepository;
    private final BranchRepository branchRepository;
    private final UserRepository userRepository;
    private final UserBranchRepository userBranchRepository;
    private final UserCredentialRepository credentialRepository;
    private final UserRoleRepository userRoleRepository;
    private final RoleRepository roleRepository;
    private final StaffScopeService scope;
    private final AuthorizationService authorizationService;
    private final NotificationEventPublisher notificationPublisher;
    private final AuditService auditService;
    private final UserService userService;
    private final TenantRoleProvisioner roleProvisioner;
    private final TenantHostResolver tenantHostResolver;
    private final Duration tokenLifetime;
    private final String inviteUrlTemplate;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;

    public StaffInvitationService(StaffInvitationRepository repository,
                                  StaffOnboardingChecklistRepository checklistRepository,
                                  OrganizationRepository organizationRepository,
                                  BranchRepository branchRepository,
                                  UserRepository userRepository,
                                  UserBranchRepository userBranchRepository,
                                  UserCredentialRepository credentialRepository,
                                  UserRoleRepository userRoleRepository,
                                  RoleRepository roleRepository,
                                  StaffScopeService scope,
                                  AuthorizationService authorizationService,
                                  NotificationEventPublisher notificationPublisher,
                                  AuditService auditService,
                                  UserService userService,
                                  TenantRoleProvisioner roleProvisioner,
                                  TenantHostResolver tenantHostResolver,
                                  @Value("${hms.staff.invitation.token-ttl-hours:48}") long tokenTtlHours,
                                  @Value("${hms.invitation.accept-url-template:"
                                          + "http://{slug}.localhost:5173/accept-invitation?token=__TOKEN__}")
                                  String inviteUrlTemplate,
                                  org.springframework.jdbc.core.JdbcTemplate jdbc) {
        if (tokenTtlHours < 1 || tokenTtlHours > 720) {
            throw new IllegalArgumentException("Invitation token TTL must be 1 to 720 hours");
        }
        if (inviteUrlTemplate == null || !inviteUrlTemplate.contains(TOKEN_PLACEHOLDER)) {
            throw new IllegalArgumentException("Invitation URL template must contain " + TOKEN_PLACEHOLDER);
        }
        this.repository = repository;
        this.checklistRepository = checklistRepository;
        this.organizationRepository = organizationRepository;
        this.branchRepository = branchRepository;
        this.userRepository = userRepository;
        this.userBranchRepository = userBranchRepository;
        this.credentialRepository = credentialRepository;
        this.userRoleRepository = userRoleRepository;
        this.roleRepository = roleRepository;
        this.scope = scope;
        this.authorizationService = authorizationService;
        this.notificationPublisher = notificationPublisher;
        this.auditService = auditService;
        this.userService = userService;
        this.roleProvisioner = roleProvisioner;
        this.tenantHostResolver = tenantHostResolver;
        this.tokenLifetime = Duration.ofHours(tokenTtlHours);
        this.inviteUrlTemplate = inviteUrlTemplate;
        this.jdbc = jdbc;
    }

    /**
     * Creates and dispatches a branch-scoped staff invitation for an already-created pending
     * staff profile. Called from the onboarding service within the same transaction.
     */
    @Transactional
    public StaffInvitation issue(UUID organizationId, UUID branchId, UUID userId, String email,
                                 String roleCode, UUID departmentId, String doctorLevel) {
        return issue(organizationId, branchId, userId, email, roleCode, departmentId, doctorLevel, true);
    }

    @Transactional
    public StaffInvitation issue(UUID organizationId, UUID branchId, UUID userId, String email,
                                 String roleCode, UUID departmentId, String doctorLevel, boolean sendNow) {
        Instant now = Instant.now();
        StaffInvitation invitation = new StaffInvitation();
        String raw = generateRawToken();
        invitation.setOrganizationId(organizationId);
        invitation.setBranchId(branchId);
        invitation.setUserId(userId);
        invitation.setEmail(email);
        invitation.setRoleCode(roleCode);
        invitation.setDepartmentId(departmentId);
        invitation.setDoctorLevel(doctorLevel);
        invitation.setTokenHash(hash(raw));
        invitation.setStatus(StaffInvitation.STATUS_PENDING);
        invitation.setResendCount(0);
        invitation.setExpiresAt(now.plus(tokenLifetime));
        invitation.setCreatedBy(authorizationService.currentUserId());
        invitation.setCreatedAt(now);
        invitation.setUpdatedAt(now);
        StaffInvitation saved = repository.save(invitation);

        if (sendNow) {
            dispatch(saved, raw, now);
            saved.setStatus(StaffInvitation.STATUS_SENT);
            saved.setLastSentAt(now);
            saved = repository.save(saved);
        }

        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, sendNow ? "STAFF_INVITATION_SENT" : "STAFF_INVITATION_DEFERRED", ENTITY_TYPE, saved.getId())
                .withOrganization(organizationId));
        return saved;
    }

    @Transactional(readOnly = true)
    public PageResponse<StaffInvitationResponse> list(UUID branchId, String status, int page, int size) {
        authorizationService.requirePermission("USER_VIEW");
        Set<UUID> scopedBranches = scope.scopedBranchIds();
        if (scopedBranches.isEmpty()) {
            throw new AuthorizationException("BRANCH_ACCESS_DENIED", "Branch access denied");
        }
        if (branchId != null && !scopedBranches.contains(branchId)) {
            throw new AuthorizationException("BRANCH_ACCESS_DENIED", "Branch access denied");
        }
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC,
            "createdAt"));
        List<StaffInvitation> all = repository.findByBranchIdInOrderByCreatedAtDesc(
                branchId == null ? scopedBranches : Set.of(branchId));
        List<StaffInvitation> filtered = status == null || status.isBlank()
                ? all
                : all.stream().filter(invitation -> status.equalsIgnoreCase(invitation.getStatus())).toList();
        Page<StaffInvitation> result = new org.springframework.data.domain.PageImpl<>(
                paginate(filtered, pageable), pageable, filtered.size());
        return PageResponse.from(result, StaffInvitationMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public StaffInvitationResponse get(UUID id) {
        authorizationService.requirePermission("USER_VIEW");
        return StaffInvitationMapper.toResponse(requireScoped(id));
    }

    @Transactional
    public StaffInvitationResponse resend(UUID id) {
        authorizationService.requirePermission("USER_UPDATE");
        StaffInvitation invitation = requireScoped(id);
        if (invitation.getUserId() != null) {
            return resendForStaff(invitation.getUserId());
        }
        return resendInternal(id, false);
    }

    /** Resends immediately after an administrator changes a pending account email. */
    @Transactional
    public StaffInvitationResponse resendForEmailChange(UUID id) {
        authorizationService.requirePermission("USER_UPDATE");
        return resendInternal(id, true);
    }

    /** Used by account-access UI when a pending account needs its activation link again. */
    @Transactional
    public StaffInvitationResponse resendForStaff(UUID userId) {
        authorizationService.requirePermission("USER_UPDATE");
        User staff = scope.requireStaff(userId);
        guardPendingAccount(staff);
        List<UUID> branchIds = List.copyOf(scope.scopedBranchIds());
        List<StaffInvitation> invitations = repository.findByUserIdAndOrganizationIdAndBranchIdInForUpdate(
                userId, staff.getOrganizationId(), branchIds);
        Instant now = Instant.now();
        StaffInvitation latest = invitations.stream().findFirst().orElse(null);
        if (latest != null && !List.of(StaffInvitation.STATUS_PENDING, StaffInvitation.STATUS_SENT,
                StaffInvitation.STATUS_EXPIRED, "FAILED", StaffInvitation.STATUS_REVOKED).contains(latest.getStatus())) {
            throw new BusinessValidationException("INVITATION_NOT_RESENDABLE",
                    "This staff invitation cannot be resent");
        }
        StaffInvitation active = latest != null
                && (StaffInvitation.STATUS_PENDING.equals(latest.getStatus())
                || StaffInvitation.STATUS_SENT.equals(latest.getStatus()))
                && latest.getExpiresAt() != null && latest.getExpiresAt().isAfter(now)
                ? latest : null;
        if (active != null) {
            return rotateAndDispatch(active, now, "STAFF_INVITATION_RESENT", false);
        }

        for (StaffInvitation invitation : invitations) {
            if (StaffInvitation.STATUS_PENDING.equals(invitation.getStatus())
                    || StaffInvitation.STATUS_SENT.equals(invitation.getStatus())) {
                invitation.setStatus(StaffInvitation.STATUS_EXPIRED);
            }
            if (!StaffInvitation.STATUS_ACCEPTED.equals(invitation.getStatus())) {
                invitation.setTokenHash(hash(generateRawToken()));
                invitation.setUpdatedAt(now);
                repository.save(invitation);
            }
        }

        InvitationContext context = invitations.stream()
                .map(this::contextFrom)
                .filter(candidate -> isUsableContext(staff, candidate, branchIds))
                .findFirst()
                .orElseGet(() -> findInvitationContext(staff, branchIds));
        StaffInvitation reissued = new StaffInvitation();
        reissued.setOrganizationId(staff.getOrganizationId());
        reissued.setBranchId(context.branchId());
        reissued.setUserId(userId);
        reissued.setEmail(staff.getEmail());
        reissued.setRoleCode(context.roleCode());
        reissued.setDepartmentId(context.departmentId());
        reissued.setDoctorLevel(context.doctorLevel());
        String raw = generateRawToken();
        reissued.setTokenHash(hash(raw));
        reissued.setStatus(StaffInvitation.STATUS_PENDING);
        reissued.setResendCount(0);
        reissued.setExpiresAt(now.plus(tokenLifetime));
        reissued.setLastSentAt(now);
        reissued.setCreatedBy(authorizationService.currentUserId());
        reissued.setCreatedAt(now);
        reissued.setUpdatedAt(now);
        StaffInvitation saved = repository.save(reissued);
        dispatch(saved, raw, now);
        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "STAFF_INVITATION_REISSUED", ENTITY_TYPE, saved.getId())
                .withOrganization(saved.getOrganizationId()));
        return StaffInvitationMapper.toResponse(saved);
    }

    private StaffInvitationResponse resendInternal(UUID id, boolean emailChanged) {
        repository.findByIdForUpdate(id).orElseThrow(() -> new ResourceNotFoundException("INVITATION_NOT_FOUND", "Invitation not found"));
        StaffInvitation invitation = requireScoped(id);
        if (invitation.getUserId() != null) {
            User staff = userRepository.findById(invitation.getUserId()).orElseThrow(() ->
                    new ResourceNotFoundException("USER_NOT_FOUND", "Staff account not found"));
            scope.requireStaffInScope(staff);
            guardPendingAccount(staff);
        }
        Instant now = Instant.now();
        if (!StaffInvitation.STATUS_PENDING.equals(invitation.getStatus())
                && !StaffInvitation.STATUS_SENT.equals(invitation.getStatus())
                && !StaffInvitation.STATUS_EXPIRED.equals(invitation.getStatus())
                && !"FAILED".equals(invitation.getStatus())) {
            throw new BusinessValidationException("INVITATION_NOT_RESENDABLE",
                    "Only pending or sent invitations can be resent");
        }
        return rotateAndDispatch(invitation, now, "STAFF_INVITATION_RESENT", !emailChanged);
    }

    private StaffInvitationResponse rotateAndDispatch(
            StaffInvitation invitation, Instant now, String auditAction, boolean enforceRateLimit) {
        Integer resendCount = invitation.getResendCount();
        if (resendCount != null && resendCount >= MAX_RESENDS) {
            throw new BusinessValidationException("INVITATION_RESEND_LIMIT",
                    "This invitation has reached its resend limit");
        }
        if (enforceRateLimit && invitation.getLastSentAt() != null
                && invitation.getLastSentAt().plus(MIN_RESEND_INTERVAL).isAfter(now)) {
            throw new BusinessValidationException("INVITATION_RESEND_RATE_LIMITED",
                    "Please wait before resending this invitation");
        }
        // A staff email may have been corrected by an administrator after the
        // invitation was first issued. Always bind a replacement link to the
        // current account email so acceptance cannot fail its identity check.
        if (invitation.getUserId() != null) {
            userRepository.findById(invitation.getUserId()).ifPresent(user -> {
                if (user.getEmail() != null && !user.getEmail().equalsIgnoreCase(invitation.getEmail())) {
                    invitation.setEmail(user.getEmail());
                }
            });
        }
        String raw = generateRawToken();
        invitation.setTokenHash(hash(raw));
        invitation.setExpiresAt(now.plus(tokenLifetime));
        invitation.setStatus(StaffInvitation.STATUS_SENT);
        invitation.setResendCount((resendCount == null ? 0 : resendCount) + 1);
        invitation.setLastSentAt(now);
        invitation.setUpdatedAt(now);
        StaffInvitation saved = repository.save(invitation);
        dispatch(saved, raw, now);
        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, auditAction, ENTITY_TYPE, saved.getId())
                .withOrganization(saved.getOrganizationId()));
        return StaffInvitationMapper.toResponse(saved);
    }

    private void guardPendingAccount(User staff) {
        if (!"PENDING_ACTIVATION".equals(staff.getAccountStatus())
                || credentialRepository.findByUserId(staff.getId()).isPresent()) {
            throw new ConflictException("STAFF_ACCOUNT_ALREADY_ACTIVATED",
                    "Only pending activation accounts can be resent. Active or credentialed accounts must use Password Reset.");
        }
    }

    private InvitationContext contextFrom(StaffInvitation invitation) {
        return new InvitationContext(invitation.getBranchId(), invitation.getRoleCode(),
                invitation.getDepartmentId(), invitation.getDoctorLevel());
    }

    private boolean isUsableContext(User staff, InvitationContext context, List<UUID> branchIds) {
        if (context.branchId() == null || !branchIds.contains(context.branchId())
                || context.roleCode() == null || context.roleCode().isBlank()
                || !userBranchRepository.existsByUserIdAndBranchIdAndStatus(
                        staff.getId(), context.branchId(), "ACTIVE")) {
            return false;
        }
        var branch = branchRepository.findById(context.branchId()).orElse(null);
        return branch != null && "ACTIVE".equals(branch.getStatus())
                && staff.getOrganizationId().equals(branch.getOrganization().getId());
    }

    private InvitationContext findInvitationContext(User staff, List<UUID> branchIds) {
        for (UserRole assignment : userRoleRepository.findByUserIdAndStatus(staff.getId(), "ACTIVE")) {
            UUID branchId = assignment.getBranchId();
            if (!staff.getOrganizationId().equals(assignment.getOrganizationId())
                    || branchId == null || !branchIds.contains(branchId)
                    || !userBranchRepository.existsByUserIdAndBranchIdAndStatus(
                            staff.getId(), branchId, "ACTIVE")) {
                continue;
            }
            var branch = branchRepository.findById(branchId).orElse(null);
            Role role = roleRepository.findById(assignment.getRoleId()).orElse(null);
            if (branch == null || !"ACTIVE".equals(branch.getStatus())
                    || !staff.getOrganizationId().equals(branch.getOrganization().getId())
                    || role == null || !staff.getOrganizationId().equals(role.getOrganizationId())) {
                continue;
            }
            return new InvitationContext(branchId, role.getCode(), null, null);
        }
        throw new ConflictException("STAFF_INVITATION_CONTEXT_MISSING",
                "No active branch and role assignment is available for this staff account.");
    }

    private record InvitationContext(UUID branchId, String roleCode, UUID departmentId, String doctorLevel) { }

    @Transactional
    public StaffInvitationResponse revoke(UUID id) {
        authorizationService.requirePermission("USER_UPDATE");
        repository.findByIdForUpdate(id).orElseThrow(() -> new ResourceNotFoundException("INVITATION_NOT_FOUND", "Invitation not found"));
        StaffInvitation invitation = requireScoped(id);
        if (StaffInvitation.STATUS_ACCEPTED.equals(invitation.getStatus())
                || StaffInvitation.STATUS_REVOKED.equals(invitation.getStatus())) {
            throw new BusinessValidationException("INVITATION_NOT_REVOCABLE",
                    "Only a non-accepted invitation can be revoked");
        }
        Instant now = Instant.now();
        invitation.setStatus(StaffInvitation.STATUS_REVOKED);
        invitation.setRevokedAt(now);
        invitation.setUpdatedAt(now);
        StaffInvitation saved = repository.save(invitation);
        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "STAFF_INVITATION_REVOKED", ENTITY_TYPE, saved.getId())
                .withOrganization(saved.getOrganizationId()));
        return StaffInvitationMapper.toResponse(saved);
    }

    /** Publicly validates a raw invitation token so the acceptance screen can render context. */
    @Transactional
    public StaffInvitationValidateResponse validate(String rawToken) {
        return validate(rawToken, null);
    }

    @Transactional
    public StaffInvitationValidateResponse validate(String rawToken, String requestHost) {
        UUID requestOrganizationId = requireTenantOrganization(requestHost);
        if (rawToken == null || rawToken.isBlank()) {
            throw new BusinessValidationException("INVITATION_TOKEN_REQUIRED", "An invitation token is required");
        }
        StaffInvitation invitation = repository.findByTokenHash(hash(rawToken))
                .orElseThrow(() -> new ResourceNotFoundException("INVITATION_NOT_FOUND", "Invitation not found"));
        requireMatchingInvitationOrganization(requestOrganizationId, invitation.getOrganizationId());
        Instant now = Instant.now();
        boolean pending = StaffInvitation.STATUS_PENDING.equals(invitation.getStatus())
                || StaffInvitation.STATUS_SENT.equals(invitation.getStatus());
        if (pending && !invitation.getExpiresAt().isAfter(now)) {
            invitation.setStatus(StaffInvitation.STATUS_EXPIRED);
            invitation.setUpdatedAt(now);
            repository.save(invitation);
            pending = false;
        }
        boolean valid = pending && invitation.getExpiresAt().isAfter(now);
        Organization organization = organizationRepository.findById(invitation.getOrganizationId()).orElse(null);
        String branchName = branchRepository.findById(invitation.getBranchId())
.map(branch -> branch.getName()).orElse(null);
        return new StaffInvitationValidateResponse(
                invitation.getOrganizationId(),
                organization == null ? null : organization.getName(),
                invitation.getBranchId(),
                branchName,
                invitation.getEmail(),
                invitation.getRoleCode(),
                invitation.getStatus(),
                invitation.getExpiresAt(),
                valid);
    }

    /**
     * Accepts an invitation: sets the initial password, activates the login account, re-ensures
     * role/branch scope and transitions the invitation to {@code ACCEPTED} atomically. Single-use
     * is enforced by a pessimistic row lock and the status guard.
     */
    @Transactional
    public StaffInvitationAcceptResponse accept(StaffInvitationAcceptRequest request) {
        return accept(request, null);
    }

    @Transactional
    public StaffInvitationAcceptResponse accept(StaffInvitationAcceptRequest request, String requestHost) {
        UUID requestOrganizationId = requireTenantOrganization(requestHost);
        if (request == null || request.token() == null || request.token().isBlank()) {
            throw new BusinessValidationException("INVITATION_TOKEN_REQUIRED", "An invitation token is required");
        }
        StaffInvitation invitation = repository.findByTokenHashForUpdate(hash(request.token()))
                .orElseThrow(() -> new ResourceNotFoundException("INVITATION_NOT_FOUND", "Invitation not found"));
        requireMatchingInvitationOrganization(requestOrganizationId, invitation.getOrganizationId());
        Instant now = Instant.now();
        boolean pending = StaffInvitation.STATUS_PENDING.equals(invitation.getStatus())
                || StaffInvitation.STATUS_SENT.equals(invitation.getStatus());
        if (!pending) {
            throw new BusinessValidationException("INVITATION_NOT_PENDING",
                    "This invitation is no longer valid or has already been used");
        }
        if (!invitation.getExpiresAt().isAfter(now)) {
            invitation.setStatus(StaffInvitation.STATUS_EXPIRED);
            invitation.setUpdatedAt(now);
            repository.save(invitation);
            throw new BusinessValidationException("INVITATION_EXPIRED", "This invitation has expired");
        }
        if (invitation.getUserId() == null) {
            throw new BusinessValidationException("INVITATION_NOT_PENDING",
                    "This invitation is not linked to a staff account");
        }
        Organization organization = organizationRepository.findById(invitation.getOrganizationId())
                .orElseThrow(() -> new BusinessValidationException("INVITATION_ORGANIZATION_UNAVAILABLE",
                        "The hospital for this invitation is no longer available"));
        if (!"ACTIVE".equals(organization.getStatus())) {
            throw new BusinessValidationException("INVITATION_ORGANIZATION_UNAVAILABLE",
                    "The hospital for this invitation is no longer active");
        }
        User staff = userRepository.findById(invitation.getUserId()).orElseThrow(() ->
                new ResourceNotFoundException("USER_NOT_FOUND", "Staff account not found"));
        if (!invitation.getOrganizationId().equals(staff.getOrganizationId())
                || !"ACTIVE".equals(staff.getStatus()) || !"PENDING_ACTIVATION".equals(staff.getAccountStatus())
                || !Boolean.TRUE.equals(jdbc.queryForObject("select exists(select 1 from user_branches ub "
                    + "join branches b on b.id = ub.branch_id where ub.user_id = ? and ub.branch_id = ? "
                    + "and ub.status = 'ACTIVE' and b.status = 'ACTIVE' and b.organization_id = ?)",
                    Boolean.class, staff.getId(), invitation.getBranchId(), invitation.getOrganizationId()))) {
            throw new BusinessValidationException("INVITATION_NOT_PENDING", "This invitation is no longer valid");
        }
        if (!staff.getEmail().equalsIgnoreCase(invitation.getEmail())) {
            throw new BusinessValidationException("INVITATION_EMAIL_MISMATCH",
                    "The invitation does not match the staff account");
        }

        userService.activateAccountWithPassword(staff.getId(), request.password());

        var role = roleProvisioner.ensureRole(invitation.getOrganizationId(), invitation.getRoleCode());
        roleProvisioner.ensureRoleAssignment(staff.getId(), invitation.getOrganizationId(), role.getId(),
                invitation.getBranchId(), staff.getId());
        roleProvisioner.ensureBranchAssignment(staff.getId(), invitation.getOrganizationId(),
                invitation.getBranchId(), staff.getId());

        invitation.setStatus(StaffInvitation.STATUS_ACCEPTED);
        invitation.setAcceptedAt(now);
        invitation.setUpdatedAt(now);
        repository.save(invitation);

        checklistRepository.findByUserId(staff.getId()).ifPresent(checklist -> {
            checklist.setInvitationAccepted(true);
            checklist.setAccountActivated(true);
            checklist.setUpdatedAt(now);
            checklistRepository.save(checklist);
        });

        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "STAFF_INVITATION_ACCEPTED", ENTITY_TYPE, invitation.getId())
                .withOrganization(invitation.getOrganizationId()));

        if (invitation.getCreatedBy() != null && !invitation.getCreatedBy().equals(staff.getId())) {
            String branchName = invitation.getBranchId() == null ? "the assigned branch"
                    : branchRepository.findById(invitation.getBranchId())
                            .map(branch -> branch.getName())
                            .filter(name -> name != null && !name.isBlank())
                            .orElse("the assigned branch");
            notificationPublisher.publish(new NotificationEvent(
                    invitation.getOrganizationId(), invitation.getBranchId(), invitation.getCreatedBy(), null,
                    "STAFF_INVITATION_ACCEPTED", "IN_APP", null, null, Map.of(),
                    "Staff invitation accepted", "A staff member accepted the invitation for " + branchName + ".", now));
        }

        return new StaffInvitationAcceptResponse(
                staff.getId(), invitation.getOrganizationId(), invitation.getBranchId(),
                invitation.getEmail(), invitation.getRoleCode(), "ACTIVE");
    }

    private UUID requireTenantOrganization(String requestHost) {
        if (tenantHostResolver == null || requestHost == null || requestHost.isBlank()) {
            throw new UnauthorizedException("INVITATION_TENANT_MISMATCH",
                    "This invitation does not belong to this hospital URL");
        }
        TenantHostResolver.HostResolution host = tenantHostResolver.classify(requestHost);
        if (host.type() != TenantHostResolver.HostType.TENANT || host.organizationId() == null) {
            throw new UnauthorizedException("INVITATION_TENANT_MISMATCH",
                    "This invitation does not belong to this hospital URL");
        }
        return host.organizationId();
    }

    private void requireMatchingInvitationOrganization(UUID requestOrganizationId, UUID invitationOrganizationId) {
        if (invitationOrganizationId == null || !requestOrganizationId.equals(invitationOrganizationId)) {
            throw new UnauthorizedException("INVITATION_TENANT_MISMATCH",
                    "This invitation does not belong to this hospital URL");
        }
    }

    /** Marks a delivered invitation as FAILED when the notification pipeline cannot deliver it. */
    @Transactional
    public void markFailed(UUID invitationId) {
        repository.findById(invitationId).ifPresent(invitation -> {
            if (!StaffInvitation.STATUS_ACCEPTED.equals(invitation.getStatus())) {
                invitation.setStatus(StaffInvitation.STATUS_FAILED);
                invitation.setUpdatedAt(Instant.now());
                repository.save(invitation);
            }
        });
    }

    private void dispatch(StaffInvitation invitation, String rawToken, Instant now) {
        Organization organization = organizationRepository.findById(invitation.getOrganizationId()).orElse(null);
        String inviteUrl = inviteUrlTemplate.replace(TOKEN_PLACEHOLDER, rawToken);
        if (organization != null && organization.getSlug() != null && !organization.getSlug().isBlank()) {
            inviteUrl = inviteUrl.replace("{slug}", organization.getSlug());
        }
        inviteUrl = inviteUrl + (inviteUrl.contains("?") ? "&" : "?") + "type=staff";
        long expiresInDays = Math.max(1L, (long) Math.ceil(tokenLifetime.toHours() / 24.0));
        notificationPublisher.publish(new NotificationEvent(
                invitation.getOrganizationId(), invitation.getBranchId(), null, null,
                TEMPLATE_CODE, CHANNEL_EMAIL, invitation.getEmail(), TEMPLATE_CODE,
                Map.of("organizationName", organization == null ? "HMS" : organization.getName(),
                        "inviteUrl", inviteUrl, "expiresInDays", expiresInDays),
                null, null, now));
    }

    private StaffInvitation requireScoped(UUID id) {
        StaffInvitation invitation = repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException("INVITATION_NOT_FOUND", "Invitation not found"));
        UUID organizationId = scope.organizationId();
        if (!organizationId.equals(invitation.getOrganizationId())) {
            throw new ResourceNotFoundException("INVITATION_NOT_FOUND", "Invitation not found");
        }
        scope.requireBranchInScope(invitation.getBranchId());
        return invitation;
    }

    private static List<StaffInvitation> paginate(List<StaffInvitation> all, Pageable pageable) {
        int from = (int) pageable.getOffset();
        if (from >= all.size()) {
            return List.of();
        }
        int to = Math.min(from + pageable.getPageSize(), all.size());
        return all.subList(from, to);
    }

    static String generateRawToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hash(String rawToken) {
        if (rawToken == null || rawToken.isBlank() || rawToken.length() > 1024) {
            throw new BusinessValidationException("INVITATION_TOKEN_REQUIRED", "An invitation token is required");
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashed);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }
}
