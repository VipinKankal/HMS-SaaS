package com.hms.modules.invitation.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.modules.auth.service.TenantHostResolver;
import com.hms.modules.auth.service.TenantUrlBuilder;
import com.hms.modules.branch.entity.Branch;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.exception.UnauthorizedException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.security.PlatformAccessService;
import com.hms.modules.invitation.dto.request.HospitalOwnerInvitationRequest;
import com.hms.modules.invitation.dto.request.InvitationAcceptRequest;
import com.hms.modules.invitation.dto.response.HospitalOwnerInvitationResponse;
import com.hms.modules.invitation.dto.response.InvitationAcceptResponse;
import com.hms.modules.invitation.dto.response.InvitationValidateResponse;
import com.hms.modules.invitation.entity.HospitalOwnerInvitation;
import com.hms.modules.invitation.mapper.HospitalOwnerInvitationMapper;
import com.hms.modules.invitation.repository.HospitalOwnerInvitationRepository;
import com.hms.modules.onboarding.entity.BranchOnboarding;
import com.hms.modules.onboarding.repository.BranchOnboardingRepository;
import com.hms.modules.notification.event.NotificationEvent;
import com.hms.modules.notification.event.NotificationEventPublisher;
import com.hms.modules.organization.entity.Organization;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.security.rbac.entity.Role;
import com.hms.security.rbac.service.TenantRoleProvisioner;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.entity.UserBranch;
import com.hms.modules.user.repository.UserRepository;
import com.hms.modules.user.repository.UserBranchRepository;
import com.hms.modules.user.service.UserService;

/**
 * Issues, validates, accepts and tracks one-time hospital invitations (FLOW-01
 * owner onboarding
 * and FLOW-02 administrator onboarding). The raw bearer token is never
 * persisted — only its
 * SHA-256 digest — and is delivered to the recipient through the notification
 * pipeline.
 *
 * <p>
 * Platform administrators ({@code SUPER_ADMIN}) may issue owner or
 * administrator invitations for any hospital in their scope. A hospital owner
 * may issue
 * administrator invitations for their own organization, each pinned to a
 * specific branch.
 * </p>
 */
@Service
public class HospitalOwnerInvitationService {

    private static final String AUDIT_MODULE = "INVITATION";
    private static final String AUDIT_ENTITY_TYPE = "HospitalOwnerInvitation";
    private static final String OWNER_TEMPLATE_CODE = "HOSPITAL_OWNER_INVITATION";
    private static final String ADMIN_TEMPLATE_CODE = "HOSPITAL_ADMIN_INVITATION";
    private static final String CHANNEL_EMAIL = "EMAIL";
    private static final String TOKEN_PLACEHOLDER = "__TOKEN__";
    private static final String NOT_FOUND_CODE = "INVITATION_NOT_FOUND";

    private static final String ROLE_HOSPITAL_OWNER = TenantRoleProvisioner.HOSPITAL_OWNER;
    private static final String ROLE_HOSPITAL_ADMIN = TenantRoleProvisioner.HOSPITAL_ADMIN;
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final Duration RESEND_MIN_INTERVAL = Duration.ofMinutes(5);

    private final HospitalOwnerInvitationRepository repository;
    private final OrganizationRepository organizationRepository;
    private final BranchRepository branchRepository;
    private final UserRepository userRepository;
    private final UserBranchRepository userBranchRepository;
    private final PlatformAccessService access;
    private final AuthorizationService authorization;
    private final NotificationEventPublisher notificationPublisher;
    private final AuditService auditService;
    private final UserService userService;
    private final TenantRoleProvisioner roleProvisioner;
    private final Duration tokenLifetime;
    private final String inviteUrlTemplate;
    private final String hospitalLoginUrlTemplate;
    private final TenantHostResolver tenantHostResolver;
    private final BranchOnboardingRepository onboardingRepository;
    private final InvitationTokenService invitationTokenService;
    private final TenantUrlBuilder tenantUrls;

    @Autowired
    public HospitalOwnerInvitationService(HospitalOwnerInvitationRepository repository,
            OrganizationRepository organizationRepository,
            BranchRepository branchRepository,
            UserRepository userRepository,
            UserBranchRepository userBranchRepository,
            PlatformAccessService access,
            AuthorizationService authorization,
            NotificationEventPublisher notificationPublisher,
            AuditService auditService,
            UserService userService,
            TenantRoleProvisioner roleProvisioner,
            @Value("${hms.invitation.token-ttl-hours:72}") long tokenTtlHours,
            @Value("${hms.invitation.accept-url-template:"
                    + "https://{slug}.app.hms-saas.local/accept-invitation?token=__TOKEN__}") String inviteUrlTemplate,
            @Value("${hms.tenant.login-url-template:http://{slug}.vishukankal.com/login}") String hospitalLoginUrlTemplate,
            TenantHostResolver tenantHostResolver,
            BranchOnboardingRepository onboardingRepository,
            InvitationTokenService invitationTokenService, TenantUrlBuilder tenantUrls) {
        if (tokenTtlHours < 1 || tokenTtlHours > 720) {
            throw new IllegalArgumentException("Invitation token TTL must be 1 to 720 hours");
        }
        if (inviteUrlTemplate == null || !inviteUrlTemplate.contains(TOKEN_PLACEHOLDER)
                || !inviteUrlTemplate.contains("{slug}")) {
            throw new IllegalArgumentException("Invitation URL template must contain {slug} and " + TOKEN_PLACEHOLDER);
        }
        this.repository = repository;
        this.organizationRepository = organizationRepository;
        this.branchRepository = branchRepository;
        this.userRepository = userRepository;
        this.userBranchRepository = userBranchRepository;
        this.access = access;
        this.authorization = authorization;
        this.notificationPublisher = notificationPublisher;
        this.auditService = auditService;
        this.userService = userService;
        this.roleProvisioner = roleProvisioner;
        this.tokenLifetime = Duration.ofHours(tokenTtlHours);
        this.inviteUrlTemplate = inviteUrlTemplate;
        this.hospitalLoginUrlTemplate = hospitalLoginUrlTemplate;
        this.tenantHostResolver = tenantHostResolver;
        this.onboardingRepository = onboardingRepository;
        this.invitationTokenService = invitationTokenService;
        this.tenantUrls = tenantUrls;
    }

    /** Compatibility constructor retained for focused tests that do not issue tokens. */
    public HospitalOwnerInvitationService(HospitalOwnerInvitationRepository repository,
            OrganizationRepository organizationRepository, BranchRepository branchRepository,
            UserRepository userRepository, UserBranchRepository userBranchRepository,
            PlatformAccessService access, AuthorizationService authorization,
            NotificationEventPublisher notificationPublisher, AuditService auditService,
            UserService userService, TenantRoleProvisioner roleProvisioner, long tokenTtlHours,
            String inviteUrlTemplate, String hospitalLoginUrlTemplate,
            TenantHostResolver tenantHostResolver, BranchOnboardingRepository onboardingRepository) {
        this(repository, organizationRepository, branchRepository, userRepository, userBranchRepository, access,
                authorization, notificationPublisher, auditService, userService, roleProvisioner, tokenTtlHours,
                inviteUrlTemplate, hospitalLoginUrlTemplate, tenantHostResolver, onboardingRepository, null, null);
    }

    /** Compatibility constructor for callers compiled against the pre-builder full signature. */
    public HospitalOwnerInvitationService(HospitalOwnerInvitationRepository repository,
            OrganizationRepository organizationRepository, BranchRepository branchRepository,
            UserRepository userRepository, UserBranchRepository userBranchRepository,
            PlatformAccessService access, AuthorizationService authorization,
            NotificationEventPublisher notificationPublisher, AuditService auditService,
            UserService userService, TenantRoleProvisioner roleProvisioner, long tokenTtlHours,
            String inviteUrlTemplate, String hospitalLoginUrlTemplate,
            TenantHostResolver tenantHostResolver, BranchOnboardingRepository onboardingRepository,
            InvitationTokenService invitationTokenService) {
        this(repository, organizationRepository, branchRepository, userRepository, userBranchRepository, access,
                authorization, notificationPublisher, auditService, userService, roleProvisioner, tokenTtlHours,
                inviteUrlTemplate, hospitalLoginUrlTemplate, tenantHostResolver, onboardingRepository,
                invitationTokenService, null);
    }

    /**
     * Compatibility constructor for focused service tests and non-Spring callers.
     */
    public HospitalOwnerInvitationService(HospitalOwnerInvitationRepository repository,
            OrganizationRepository organizationRepository,
            BranchRepository branchRepository,
            UserRepository userRepository,
            PlatformAccessService access,
            AuthorizationService authorization,
            NotificationEventPublisher notificationPublisher,
            AuditService auditService,
            UserService userService,
            TenantRoleProvisioner roleProvisioner,
            long tokenTtlHours,
            String inviteUrlTemplate) {
        this(repository, organizationRepository, branchRepository, userRepository, null, access, authorization,
                notificationPublisher, auditService, userService, roleProvisioner, tokenTtlHours,
                inviteUrlTemplate, "http://{slug}.vishukankal.com/login", null, null, null, null);
    }

    /**
     * Compatibility constructor for tests that exercise tenant-bound invitation
     * validation.
     */
    public HospitalOwnerInvitationService(HospitalOwnerInvitationRepository repository,
            OrganizationRepository organizationRepository,
            BranchRepository branchRepository,
            UserRepository userRepository,
            PlatformAccessService access,
            AuthorizationService authorization,
            NotificationEventPublisher notificationPublisher,
            AuditService auditService,
            UserService userService,
            TenantRoleProvisioner roleProvisioner,
            long tokenTtlHours,
            String inviteUrlTemplate,
            String hospitalLoginUrlTemplate,
            TenantHostResolver tenantHostResolver) {
        this(repository, organizationRepository, branchRepository, userRepository, null, access, authorization,
                notificationPublisher, auditService, userService, roleProvisioner, tokenTtlHours,
                inviteUrlTemplate, hospitalLoginUrlTemplate, tenantHostResolver, null, null, null);
    }

    @Transactional
    public HospitalOwnerInvitationResponse create(HospitalOwnerInvitationRequest request) {
        return create(request, Instant.now(), java.util.Map.of());
    }

    @Transactional
    public HospitalOwnerInvitationResponse create(HospitalOwnerInvitationRequest request, Instant scheduledAt) {
        return create(request, scheduledAt, java.util.Map.of());
    }

    @Transactional
    public HospitalOwnerInvitationResponse create(HospitalOwnerInvitationRequest request, Instant scheduledAt,
            java.util.Map<String, Object> additionalTemplateParams) {
        boolean ownerIssued = isOwnerIssued();
        if (ownerIssued) {
            authorization.requireOrganizationMatch(request.organizationId());
        } else {
            access.requireAdministrator();
            access.requireOrganization(request.organizationId());
        }
        Organization organization = organizationRepository.findById(request.organizationId())
                .orElseThrow(() -> new ResourceNotFoundException("ORGANIZATION_NOT_FOUND", "Organization not found"));

        String requestedRole = blankToNull(request.roleCode());
        UUID branchId = request.branchId();
        String roleCode;
        if (ownerIssued) {
            // A hospital owner may only invite administrators, each pinned to a branch.
            if (requestedRole != null && !ROLE_HOSPITAL_ADMIN.equals(requestedRole)) {
                throw new BusinessValidationException("INVITATION_ROLE_FORBIDDEN",
                        "Hospital owners may only invite administrators");
            }
            roleCode = ROLE_HOSPITAL_ADMIN;
            if (branchId == null) {
                throw new BusinessValidationException("INVITATION_BRANCH_REQUIRED",
                        "A branch is required for an administrator invitation");
            }
        } else {
            roleCode = requestedRole == null ? ROLE_HOSPITAL_OWNER : requestedRole;
            if (!ROLE_HOSPITAL_OWNER.equals(roleCode) && !ROLE_HOSPITAL_ADMIN.equals(roleCode)) {
                throw new BusinessValidationException("INVITATION_ROLE_INVALID",
                        "Only hospital owner or administrator invitations are supported");
            }
            if (ROLE_HOSPITAL_ADMIN.equals(roleCode) && branchId == null) {
                throw new BusinessValidationException("INVITATION_BRANCH_REQUIRED",
                        "A branch is required for an administrator invitation");
            }
        }
        if (branchId != null) {
            requireInvitationBranch(organization.getId(), branchId, ownerIssued, roleCode);
        }
        if (!ownerIssued && ROLE_HOSPITAL_OWNER.equals(roleCode)) {
            boolean firstAuthorizedBranch = onboardingRepository != null
                    && onboardingRepository.findByOrganizationIdOrderByCreatedAtDesc(organization.getId()).stream()
                            .anyMatch(onboarding -> (BranchOnboarding.STATUS_APPROVED.equals(onboarding.getStatus())
                                    || BranchOnboarding.STATUS_ACTIVATED.equals(onboarding.getStatus())
                                    || BranchOnboarding.STATUS_INVITED.equals(onboarding.getStatus())
                                    || BranchOnboarding.STATUS_ACCEPTED.equals(onboarding.getStatus()))
                                    && onboarding.getReviewedAt() != null);
            // FLOW-1 (SUPER_ADMIN_ONBOARDING): the owner is invited immediately after
            // branch
            // registration, before branch authorization completes. FLOW-2 (HOSPITAL_OWNER
            // issued)
            // never reaches here because owners may only invite administrators.
            boolean flow1Onboarding = onboardingRepository != null
                    && onboardingRepository.findByOrganizationIdOrderByCreatedAtDesc(organization.getId()).stream()
                            .anyMatch(onboarding -> "SUPER_ADMIN_ONBOARDING".equals(onboarding.getRequestSource()));
            if (!firstAuthorizedBranch && !flow1Onboarding) {
                throw new BusinessValidationException("OWNER_INVITATION_LOCKED",
                        "An owner invitation is available only after the first branch is authorized");
            }
        }
        if (ROLE_HOSPITAL_ADMIN.equals(roleCode) && branchId != null
                && repository.existsByBranchIdAndRoleCodeAndStatusIn(branchId, ROLE_HOSPITAL_ADMIN,
                        List.of(HospitalOwnerInvitation.STATUS_PENDING, HospitalOwnerInvitation.STATUS_ACCEPTED))) {
            throw new com.hms.common.exception.ConflictException("BRANCH_ADMIN_ALREADY_ASSIGNED",
                    "This branch already has a pending or active Hospital Admin invitation");
        }

        String normalizedEmail = UserService.normalizeEmail(request.email());
        guardInvitationTargetAccount(organization.getId(), normalizedEmail);
        if (repository.existsByOrganizationIdAndEmailAndStatus(
                organization.getId(), normalizedEmail, HospitalOwnerInvitation.STATUS_PENDING)) {
            throw new com.hms.common.exception.ConflictException("INVITATION_ALREADY_PENDING",
                    "A pending invitation already exists for this email");
        }

        Instant now = Instant.now();
        HospitalOwnerInvitation invitation = new HospitalOwnerInvitation();
        invitation.setId(UUID.randomUUID());
        invitation.setOrganizationId(organization.getId());
        invitation.setEmail(normalizedEmail);
        invitation.setRoleCode(roleCode);
        invitation.setBranchId(branchId);
        invitation.setStatus(HospitalOwnerInvitation.STATUS_PENDING);
        invitation.setExpiresAt(now.plus(tokenLifetime));
        invitation.setCreatedBy(authorization.currentUserId());
        invitation.setCreatedAt(now);
        invitation.setUpdatedAt(now);
        String raw = invitationTokenService.tokenFor(invitation);
        invitation.setTokenHash(hash(raw));
        HospitalOwnerInvitation saved = repository.save(invitation);
        linkOwnerAdminInvitationToOnboarding(saved, ownerIssued, now);

        String inviteUrl = inviteUrlFor(organization, raw, roleCode);
        long expiresInDays = Math.max(1L, (long) Math.ceil(tokenLifetime.toHours() / 24.0));
        String templateCode = templateFor(roleCode);
        java.util.Map<String, Object> templateParams = new java.util.HashMap<>();
        templateParams.put("organizationName", organization.getName());
        templateParams.put("inviteUrl", "__HMS_INVITATION_URL_" + saved.getId() + "__");
        templateParams.put("expiresInDays", expiresInDays);
        if (additionalTemplateParams != null) templateParams.putAll(additionalTemplateParams);
        notificationPublisher.publish(new NotificationEvent(
                organization.getId(), branchId, null, null,
                templateCode, CHANNEL_EMAIL, normalizedEmail, templateCode,
                templateParams,
                null, null, scheduledAt));
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, templateCode + "_QUEUED", AUDIT_ENTITY_TYPE, saved.getId())
                .withOrganization(organization.getId()));
        return HospitalOwnerInvitationMapper.toResponse(saved, inviteUrl);
    }

    /**
     * Persists the owner-invitation intent during payment-gated provisioning
     * without publishing an
     * email. A later verified-payment workflow may revoke and issue the deliverable
     * invitation.
     * Keeping this separate prevents the provisioning transaction from performing
     * an external
     * side effect before payment is verified.
     */
    @Transactional
    public HospitalOwnerInvitationResponse createPaymentGatedIntent(HospitalOwnerInvitationRequest request) {
        access.requireAdministrator();
        access.requireOrganization(request.organizationId());
        Organization organization = organizationRepository.findById(request.organizationId())
                .orElseThrow(() -> new ResourceNotFoundException("ORGANIZATION_NOT_FOUND", "Organization not found"));
        String email = UserService.normalizeEmail(request.email());
        guardInvitationTargetAccount(organization.getId(), email);
        Instant now = Instant.now();
        HospitalOwnerInvitation invitation = new HospitalOwnerInvitation();
        invitation.setId(UUID.randomUUID());
        invitation.setOrganizationId(organization.getId());
        invitation.setEmail(email);
        invitation.setRoleCode(ROLE_HOSPITAL_OWNER);
        invitation.setBranchId(null);
        invitation.setStatus("PENDING_PAYMENT");
        invitation.setExpiresAt(now.plus(tokenLifetime));
        invitation.setCreatedBy(authorization.currentUserId());
        invitation.setCreatedAt(now);
        invitation.setUpdatedAt(now);
        invitation.setTokenHash(hash(invitationTokenService.tokenFor(invitation)));
        HospitalOwnerInvitation saved = repository.save(invitation);
        auditService.record(AuditService.AuditEntry.of(AUDIT_MODULE, "HOSPITAL_OWNER_INVITATION_INTENDED",
                AUDIT_ENTITY_TYPE, saved.getId()).withOrganization(organization.getId()));
        return HospitalOwnerInvitationMapper.toResponse(saved, null);
    }

    @Transactional(readOnly = true)
    public PageResponse<HospitalOwnerInvitationResponse> list(UUID organizationId, String status, int page, int size) {
        requireInvitationAccess(organizationId);
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC,
                "createdAt"));
        Page<HospitalOwnerInvitation> results = status == null || status.isBlank()
                ? repository.findByOrganizationId(organizationId, pageable)
                : repository.findByOrganizationIdAndStatus(organizationId, status, pageable);
        // Listing invitations must not recreate bearer links: signing keys can rotate between
        // development runs, and the raw link belongs only in the email delivery flow.
        return PageResponse.from(results, entity -> HospitalOwnerInvitationMapper.toResponse(entity, null));
    }

    /** Builds a bearer link only for the delivery process; no link is persisted. */
    @Transactional(readOnly = true)
    public String transientInviteUrl(UUID invitationId) {
        HospitalOwnerInvitation invitation = repository.findById(invitationId)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Invitation not found"));
        return transientInviteUrl(invitation);
    }

    private String transientInviteUrl(HospitalOwnerInvitation invitation) {
        if (!HospitalOwnerInvitation.STATUS_PENDING.equals(invitation.getStatus())
                || !invitation.getExpiresAt().isAfter(Instant.now())) {
            throw new BusinessValidationException("INVITATION_NOT_ACTIVE", "Invitation is no longer active");
        }
        String rawToken = invitationTokenService.tokenFor(invitation);
        if (!MessageDigest.isEqual(hash(rawToken).getBytes(StandardCharsets.US_ASCII),
                invitation.getTokenHash().getBytes(StandardCharsets.US_ASCII))) {
            throw new IllegalStateException("Invitation token integrity check failed");
        }
        Organization organization = organizationRepository.findById(invitation.getOrganizationId())
                .orElseThrow(() -> new ResourceNotFoundException("ORGANIZATION_NOT_FOUND", "Organization not found"));
        return inviteUrlFor(organization, rawToken, invitation.getRoleCode());
    }

    @Transactional
    public HospitalOwnerInvitationResponse revoke(UUID id) {
        HospitalOwnerInvitation invitation = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Invitation not found"));
        requireInvitationAccess(invitation.getOrganizationId());
        if (!HospitalOwnerInvitation.STATUS_PENDING.equals(invitation.getStatus())) {
            throw new BusinessValidationException("INVITATION_NOT_REVOCABLE",
                    "Only a pending invitation can be revoked");
        }
        Instant now = Instant.now();
        invitation.setStatus(HospitalOwnerInvitation.STATUS_REVOKED);
        invitation.setRevokedAt(now);
        invitation.setUpdatedAt(now);
        HospitalOwnerInvitation saved = repository.save(invitation);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "INVITATION_REVOKED", AUDIT_ENTITY_TYPE, saved.getId())
                .withOrganization(saved.getOrganizationId()));
        return HospitalOwnerInvitationMapper.toResponse(saved, null);
    }

    /**
     * Reissues a pending owner/admin invitation with a rotated token. The previous
     * row is revoked
     * first, preserving a complete audit trail and ensuring only one pending
     * invitation exists for
     * the recipient and organization. SMTP remains an after-commit outbox side
     * effect.
     */
    @Transactional
    public HospitalOwnerInvitationResponse resend(UUID id) {
        HospitalOwnerInvitation invitation = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Invitation not found"));
        requireInvitationAccess(invitation.getOrganizationId());
        Instant now = Instant.now();
        boolean pendingAndUnexpired = HospitalOwnerInvitation.STATUS_PENDING.equals(invitation.getStatus())
                && invitation.getExpiresAt() != null && invitation.getExpiresAt().isAfter(now);
        if (!pendingAndUnexpired
                && !List.of(HospitalOwnerInvitation.STATUS_PENDING, HospitalOwnerInvitation.STATUS_EXPIRED,
                        HospitalOwnerInvitation.STATUS_REVOKED, "FAILED").contains(invitation.getStatus())) {
            throw new BusinessValidationException("INVITATION_NOT_RESENDABLE",
                    "This invitation cannot be resent");
        }
        if (pendingAndUnexpired && invitation.getCreatedAt().plus(RESEND_MIN_INTERVAL).isAfter(now)) {
            throw new BusinessValidationException("INVITATION_RESEND_RATE_LIMITED",
                    "Please wait before resending this invitation");
        }
        guardInvitationTargetAccount(invitation.getOrganizationId(), invitation.getEmail());
        if (HospitalOwnerInvitation.STATUS_PENDING.equals(invitation.getStatus())) {
            boolean expired = invitation.getExpiresAt() == null || !invitation.getExpiresAt().isAfter(now);
            invitation.setStatus(expired
                    ? HospitalOwnerInvitation.STATUS_EXPIRED : HospitalOwnerInvitation.STATUS_REVOKED);
            if (!expired) invitation.setRevokedAt(now);
            invitation.setUpdatedAt(now);
            repository.save(invitation);
        }
        java.util.Map<String, Object> templateParams = new java.util.HashMap<>();
        if (ROLE_HOSPITAL_OWNER.equals(effectiveRole(invitation))) {
            Organization organization = organizationRepository.findById(invitation.getOrganizationId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "ORGANIZATION_NOT_FOUND", "Organization not found"));
            String mainBranchName = branchRepository.findByOrganizationIdOrderByNameAsc(organization.getId())
                    .stream()
                    .filter(branch -> branch.isMainBranch())
                    .map(branch -> branch.getName())
                    .findFirst()
                    .orElse("Main Branch");
            templateParams.put("mainBranchName", mainBranchName);
            String hospitalUrl = loginUrlFor(organization);
            if (hospitalUrl != null) templateParams.put("hospitalUrl", hospitalUrl);
        }
        HospitalOwnerInvitationResponse resent = create(new HospitalOwnerInvitationRequest(
                invitation.getOrganizationId(), invitation.getEmail(), invitation.getRoleCode(),
                invitation.getBranchId()), Instant.now(), templateParams);
        HospitalOwnerInvitation newInvitation = repository.findById(resent.id()).orElseThrow();
        newInvitation.setResendCount((invitation.getResendCount() == null ? 0 : invitation.getResendCount()) + 1);
        repository.save(newInvitation);
        resent = HospitalOwnerInvitationMapper.toResponse(newInvitation, resent.inviteUrl());
        auditService
                .record(AuditService.AuditEntry.of(AUDIT_MODULE, "INVITATION_REISSUED", AUDIT_ENTITY_TYPE, resent.id())
                        .withOrganization(invitation.getOrganizationId()));
        return resent;
    }

    /**
     * Publicly validates an invitation token so the acceptance screen can render
     * the hospital and
     * intended account. Expired tokens are transitioned to {@code EXPIRED}; the
     * response reports
     * {@code valid=false} rather than failing, so the UI can explain the outcome.
     */
    @Transactional
    public InvitationValidateResponse validate(String rawToken) {
        return validate(rawToken, null);
    }

    public InvitationValidateResponse validate(String rawToken, String requestHost) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new BusinessValidationException("INVITATION_TOKEN_REQUIRED", "An invitation token is required");
        }
        HospitalOwnerInvitation invitation = repository.findByTokenHash(hash(rawToken))
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Invitation not found"));
        requireInvitationTenant(requestHost, invitation.getOrganizationId());
        Instant now = Instant.now();
        if (HospitalOwnerInvitation.STATUS_PENDING.equals(invitation.getStatus())
                && !invitation.getExpiresAt().isAfter(now)) {
            invitation.setStatus(HospitalOwnerInvitation.STATUS_EXPIRED);
            invitation.setUpdatedAt(now);
            repository.save(invitation);
        }
        boolean valid = HospitalOwnerInvitation.STATUS_PENDING.equals(invitation.getStatus())
                && invitation.getExpiresAt().isAfter(now);
        Organization organization = organizationRepository.findById(invitation.getOrganizationId()).orElse(null);
        String branchName = invitation.getBranchId() == null ? null
                : branchRepository.findById(invitation.getBranchId()).map(branch -> branch.getName()).orElse(null);
        return new InvitationValidateResponse(
                invitation.getOrganizationId(),
                organization == null ? null : organization.getName(),
                organization == null ? null : organization.getOwnerName(),
                invitation.getBranchId(),
                branchName,
                invitation.getEmail(),
                effectiveRole(invitation),
                invitation.getStatus(),
                invitation.getExpiresAt(),
                valid,
                loginUrlFor(organization));
    }

    /**
     * Publicly accepts an invitation: creates the account, provisions its role and
     * branch scope,
     * and transitions the invitation to {@code ACCEPTED} atomically. Single-use is
     * enforced by a
     * pessimistic row lock plus the status guard, so concurrent acceptances cannot
     * both succeed.
     */
    @Transactional(noRollbackFor = InvitationExpiredException.class)
    public InvitationAcceptResponse accept(InvitationAcceptRequest request) {
        return accept(request, null);
    }

    @Transactional(noRollbackFor = InvitationExpiredException.class)
    public InvitationAcceptResponse accept(InvitationAcceptRequest request, String requestHost) {
        String normalizedEmail = UserService.normalizeEmail(request.email());
        HospitalOwnerInvitation invitation = repository.findByTokenHashForUpdate(hash(request.token()))
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Invitation not found"));
        requireInvitationTenant(requestHost, invitation.getOrganizationId());
        Instant now = Instant.now();
        if (!HospitalOwnerInvitation.STATUS_PENDING.equals(invitation.getStatus())) {
            throw new BusinessValidationException("INVITATION_NOT_PENDING",
                    "This invitation is no longer valid or has already been used");
        }
        if (!invitation.getExpiresAt().isAfter(now)) {
            invitation.setStatus(HospitalOwnerInvitation.STATUS_EXPIRED);
            invitation.setUpdatedAt(now);
            repository.save(invitation);
            throw new InvitationExpiredException();
        }
        if (!normalizedEmail.equals(invitation.getEmail())) {
            throw new BusinessValidationException("INVITATION_EMAIL_MISMATCH",
                    "The email address does not match this invitation");
        }
        Organization organization = organizationRepository.findById(invitation.getOrganizationId())
                .orElseThrow(() -> new BusinessValidationException("INVITATION_ORGANIZATION_UNAVAILABLE",
                        "The hospital for this invitation is no longer available"));
        if (!STATUS_ACTIVE.equals(organization.getStatus())) {
            throw new BusinessValidationException("INVITATION_ORGANIZATION_UNAVAILABLE",
                    "The hospital for this invitation is no longer active");
        }

        String roleCode = effectiveRole(invitation);
        UUID invitationBranchId = invitation.getBranchId();
        List<UUID> branchIds;
        if (ROLE_HOSPITAL_OWNER.equals(roleCode)) {
            branchIds = branchRepository
                    .findByOrganizationIdAndStatusOrderByNameAsc(organization.getId(), STATUS_ACTIVE)
                    .stream().map(branch -> branch.getId()).toList();
        } else {
            if (!userRepository.existsByOrganizationIdAndRoleCode(
                    organization.getId(), ROLE_HOSPITAL_OWNER)) {
                throw new BusinessValidationException("HOSPITAL_OWNER_ONBOARDING_PENDING",
                        "The hospital owner must activate their account before staff onboarding can begin");
            }
            if (invitationBranchId == null) {
                throw new BusinessValidationException("INVITATION_BRANCH_REQUIRED",
                        "This administrator invitation is not linked to a branch");
            }
            Branch branch = requireAcceptedAdminBranch(organization.getId(), invitationBranchId,
                    invitation.getId());
            branchIds = List.of(branch.getId());
        }

        User user = userService.createUser(
                organization.getId(),
                request.firstName(),
                request.middleName(),
                request.lastName(),
                normalizedEmail,
                request.phone(),
                null,
                STATUS_ACTIVE,
                request.password(),
                false);

        if (ROLE_HOSPITAL_OWNER.equals(roleCode)
                && !normalizedEmail.equalsIgnoreCase(organization.getOwnerEmail())) {
            organization.setOwnerEmail(normalizedEmail);
            organizationRepository.save(organization);
        }

        Role role = roleProvisioner.ensureRole(organization.getId(), roleCode);
        roleProvisioner.ensureRoleAssignment(user.getId(), organization.getId(), role.getId(), null, user.getId());
        for (UUID branchId : branchIds) {
            if (ROLE_HOSPITAL_ADMIN.equals(roleCode) && userBranchRepository != null) {
                UserBranch assignment = new UserBranch();
                assignment.setUserId(user.getId());
                assignment.setOrganizationId(organization.getId());
                assignment.setBranchId(branchId);
                assignment.setStatus("PENDING_ADMIN_ACTIVATION");
                assignment.setAssignedAt(now);
                assignment.setAssignedBy(user.getId());
                userBranchRepository.save(assignment);
            } else {
                roleProvisioner.ensureBranchAssignment(user.getId(), organization.getId(), branchId, user.getId());
            }
        }

        invitation.setStatus(HospitalOwnerInvitation.STATUS_ACCEPTED);
        invitation.setAcceptedAt(now);
        invitation.setUpdatedAt(now);
        repository.save(invitation);

        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "INVITATION_ACCEPTED", AUDIT_ENTITY_TYPE, invitation.getId())
                .withOrganization(organization.getId()));

        if (ROLE_HOSPITAL_ADMIN.equals(roleCode) && invitationBranchId != null && onboardingRepository != null) {
            onboardingRepository.findFirstByBranchIdAndStatusNotOrderByCreatedAtDesc(
                    invitationBranchId, BranchOnboarding.STATUS_CANCELLED).ifPresent(onboarding -> {
                if (onboarding.isInvitationUnlocked()
                        && (onboarding.getInvitationId() == null
                        || invitation.getId().equals(onboarding.getInvitationId()))) {
                    onboarding.setAdminEmail(normalizedEmail);
                    onboarding.setInvitationId(invitation.getId());
                    onboarding.setStatus(BranchOnboarding.STATUS_ACCEPTED);
                    if (onboarding.getInvitedAt() == null) {
                        onboarding.setInvitedAt(now);
                    }
                    onboarding.setUpdatedAt(now);
                    onboardingRepository.save(onboarding);
                }
                if (onboarding.getCreatedBy() != null) {
                    notificationPublisher.publish(new NotificationEvent(
                            organization.getId(), invitationBranchId, onboarding.getCreatedBy(), null,
                            "BRANCH_ADMIN_ACCOUNT_SETUP", "IN_APP", null, null, Map.of(),
                            "Hospital Admin account set up",
                            "The invited Hospital Admin completed account setup for "
                                    + onboarding.getBranchNameSnapshot() + ".",
                            now));
                }
            });
        }

        return new InvitationAcceptResponse(
                user.getId(), organization.getId(), invitationBranchId, normalizedEmail, roleCode);
    }

    private void requireInvitationAccess(UUID organizationId) {
        if (isOwnerIssued()) {
            authorization.requireOrganizationMatch(organizationId);
        } else {
            access.requireAdministrator();
            access.requireOrganization(organizationId);
        }
    }

    private void guardInvitationTargetAccount(UUID organizationId, String email) {
        if (userRepository.existsByEmailIgnoreCaseAndOrganizationId(email, organizationId)) {
            throw new ConflictException("USER_EMAIL_EXISTS",
                    "A user with this email already exists in this hospital");
        }
    }

    private static final class InvitationExpiredException extends BusinessValidationException {
        private InvitationExpiredException() {
            super("INVITATION_EXPIRED", "This invitation has expired");
        }
    }

    private boolean isOwnerIssued() {
        return authorization.hasRole(ROLE_HOSPITAL_OWNER)
                && !authorization.hasRole("SUPER_ADMIN");
    }

    private Branch requireInvitationBranch(UUID organizationId, UUID branchId, boolean ownerIssued, String roleCode) {
        Branch branch = branchRepository.findByIdAndOrganizationId(branchId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("BRANCH_NOT_FOUND",
                        "Branch not found for this hospital"));
        if (STATUS_ACTIVE.equals(branch.getStatus()))
            return branch;

        boolean approvedOnboarding = ownerIssued && ROLE_HOSPITAL_ADMIN.equals(roleCode)
                && "INACTIVE".equals(branch.getStatus())
                && onboardingRepository != null
                && onboardingRepository.findFirstByBranchIdAndStatusNotOrderByCreatedAtDesc(
                        branchId, BranchOnboarding.STATUS_CANCELLED)
                        .filter(onboarding -> onboarding.isInvitationUnlocked())
                        .isPresent();
        if (!approvedOnboarding) {
            throw new BusinessValidationException("BRANCH_INACTIVE", "The selected branch is not active");
        }
        return branch;
    }

    private void linkOwnerAdminInvitationToOnboarding(
            HospitalOwnerInvitation invitation, boolean ownerIssued, Instant now) {
        if (!ownerIssued || !ROLE_HOSPITAL_ADMIN.equals(invitation.getRoleCode())
                || invitation.getBranchId() == null || onboardingRepository == null) {
            return;
        }
        onboardingRepository.findFirstByBranchIdAndStatusNotOrderByCreatedAtDesc(
                invitation.getBranchId(), BranchOnboarding.STATUS_CANCELLED)
                .filter(onboarding -> onboarding.isInvitationUnlocked())
                .ifPresent(onboarding -> {
                    onboarding.setAdminEmail(invitation.getEmail());
                    onboarding.setInvitationId(invitation.getId());
                    onboarding.setStatus(BranchOnboarding.STATUS_INVITED);
                    onboarding.setInvitedAt(now);
                    onboarding.setUpdatedAt(now);
                    onboardingRepository.save(onboarding);
                });
    }

    private Branch requireAcceptedAdminBranch(UUID organizationId, UUID branchId, UUID invitationId) {
        Branch branch = branchRepository.findByIdAndOrganizationId(branchId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("BRANCH_NOT_FOUND",
                        "Branch not found for this hospital"));
        if (STATUS_ACTIVE.equals(branch.getStatus()))
            return branch;

        boolean approvedOnboardingInvitation = "INACTIVE".equals(branch.getStatus())
                && onboardingRepository != null
                && onboardingRepository.findFirstByBranchIdAndStatusNotOrderByCreatedAtDesc(
                        branchId, BranchOnboarding.STATUS_CANCELLED)
                        .filter(onboarding -> onboarding.isInvitationUnlocked())
                        .filter(onboarding -> onboarding.getInvitationId() == null
                                || invitationId.equals(onboarding.getInvitationId()))
                        .isPresent();
        if (!approvedOnboardingInvitation) {
            throw new BusinessValidationException("BRANCH_INACTIVE", "The selected branch is not active");
        }
        return branch;
    }

    private static String effectiveRole(HospitalOwnerInvitation invitation) {
        return invitation.getRoleCode() == null ? ROLE_HOSPITAL_OWNER : invitation.getRoleCode();
    }

    private String loginUrlFor(Organization organization) {
        return organization == null || organization.getSlug() == null || organization.getSlug().isBlank()
                ? null
                : tenantUrls != null ? tenantUrls.loginUrl(organization.getSlug())
                        : hospitalLoginUrlTemplate.replace("{slug}", organization.getSlug());
    }

    /** A bearer invitation is valid only on its matching active hospital host. */
    private void requireInvitationTenant(String requestHost, UUID invitationOrganizationId) {
        if (tenantHostResolver == null || requestHost == null) {
            throw new UnauthorizedException("INVITATION_TENANT_MISMATCH",
                    "This invitation does not belong to this hospital URL");
        }
        TenantHostResolver.HostResolution host = tenantHostResolver.classify(requestHost);
        if (host.type() != TenantHostResolver.HostType.TENANT
                || !invitationOrganizationId.equals(host.organizationId())) {
            throw new UnauthorizedException("INVITATION_TENANT_MISMATCH",
                    "This invitation does not belong to this hospital URL");
        }
    }

    private String inviteUrlFor(Organization organization, String rawToken, String roleCode) {
        String url = tenantUrls != null
                ? tenantUrls.invitationUrl(organization.getSlug(), rawToken, roleCode)
                : inviteUrlTemplate.replace(TOKEN_PLACEHOLDER, rawToken);
        if (tenantUrls == null && organization.getSlug() != null) {
            url = url.replace("{slug}", organization.getSlug());
        }
        String invitationType = ROLE_HOSPITAL_OWNER.equals(roleCode) ? "owner" : "admin";
        return tenantUrls != null ? url : url + (url.contains("?") ? "&" : "?") + "type=" + invitationType;
    }

    private static String templateFor(String roleCode) {
        return ROLE_HOSPITAL_ADMIN.equals(roleCode) ? ADMIN_TEMPLATE_CODE : OWNER_TEMPLATE_CODE;
    }

    private static String hash(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashed);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
