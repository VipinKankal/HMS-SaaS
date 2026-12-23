package com.hms.modules.auth.service;

import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.auth.dto.response.EmailChangeInitiationResponse;
import com.hms.modules.auth.dto.response.EmailChangeVerificationResponse;
import com.hms.modules.notification.event.NotificationEvent;
import com.hms.modules.notification.event.NotificationEventPublisher;
import com.hms.modules.organization.entity.Organization;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.modules.user.entity.EmailChangeRequest;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.repository.EmailChangeRequestRepository;
import com.hms.modules.user.repository.UserCredentialRepository;
import com.hms.modules.user.repository.UserRepository;
import com.hms.modules.user.service.UserService;
import com.hms.security.AuthorizationService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EmailChangeService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final List<String> ACTIVE_STATUSES = List.of("PENDING", "SENT");
    private static final Duration REQUEST_LIFETIME = Duration.ofMinutes(15);
    private static final Duration RESEND_COOLDOWN = Duration.ofSeconds(30);

    private final EmailChangeRequestRepository requests;
    private final UserRepository users;
    private final UserCredentialRepository credentials;
    private final OrganizationRepository organizations;
    private final NotificationEventPublisher notifications;
    private final AuditService audit;
    private final TenantUrlBuilder tenantUrls;
    private final TenantHostResolver tenantHosts;
    private final AuthorizationService authorization;

    public EmailChangeService(EmailChangeRequestRepository requests, UserRepository users,
            UserCredentialRepository credentials, OrganizationRepository organizations,
            NotificationEventPublisher notifications, AuditService audit, TenantUrlBuilder tenantUrls,
            TenantHostResolver tenantHosts, AuthorizationService authorization) {
        this.requests = requests;
        this.users = users;
        this.credentials = credentials;
        this.organizations = organizations;
        this.notifications = notifications;
        this.audit = audit;
        this.tenantUrls = tenantUrls;
        this.tenantHosts = tenantHosts;
        this.authorization = authorization;
    }

    @Transactional
    public EmailChangeInitiationResponse requestForSelf(UUID userId, UUID organizationId,
            UUID branchId, String newEmail) {
        return request(userId, organizationId, branchId, newEmail, "SELF_SERVICE", null);
    }

    @Transactional
    public EmailChangeInitiationResponse requestForAdmin(UUID userId, UUID organizationId,
            UUID branchId, UUID adminId, String newEmail, String source) {
        if (!"STAFF_ADMIN".equals(source) && !"USER_ADMIN".equals(source)) {
            throw new IllegalArgumentException("Unsupported email-change request source");
        }
        User admin = users.findById(adminId).orElseThrow(() ->
                new AuthorizationException("EMAIL_CHANGE_ADMIN_INVALID", "An authorized administrator is required"));
        if (!Objects.equals(admin.getOrganizationId(), organizationId)
                && !authorization.hasRole("SUPER_ADMIN")) {
            throw new AuthorizationException("ORGANIZATION_ACCESS_DENIED",
                    "Administrator cannot change email outside this hospital");
        }
        return request(userId, organizationId, branchId, newEmail, source, adminId);
    }

    private EmailChangeInitiationResponse request(UUID userId, UUID expectedOrganizationId, UUID branchId,
            String newEmail, String source, UUID initiatingAdminId) {
        User user = users.findByIdForUpdate(userId).orElseThrow(() ->
                new ResourceNotFoundException("USER_NOT_FOUND", "User not found"));
        if (!Objects.equals(user.getOrganizationId(), expectedOrganizationId)) {
            throw new ResourceNotFoundException("USER_NOT_FOUND", "User not found");
        }
        if (!"ACTIVE".equalsIgnoreCase(user.getAccountStatus())
                || credentials.findByUserId(userId).isEmpty()) {
            throw new ConflictException("EMAIL_CHANGE_ACCOUNT_INACTIVE",
                    "Email changes require an active account with credentials");
        }

        String normalizedEmail = UserService.normalizeEmail(newEmail);
        if (normalizedEmail.equalsIgnoreCase(user.getEmail())) {
            throw new BusinessValidationException("EMAIL_CHANGE_UNCHANGED",
                    "The requested email is already on this account");
        }
        if (emailInUse(normalizedEmail, user)) {
            throw new ConflictException("USER_EMAIL_EXISTS",
                    "A user with this email already exists in this hospital");
        }

        Instant now = Instant.now();
        List<EmailChangeRequest> active = requests.findActiveForUpdate(userId, ACTIVE_STATUSES);
        EmailChangeRequest current = active.stream()
                .filter(row -> normalizedEmail.equalsIgnoreCase(row.getRequestedEmail())
                        && source.equals(row.getRequestSource())
                        && Objects.equals(initiatingAdminId, row.getInitiatingAdminId())
                        && row.getExpiresAt().isAfter(now))
                .findFirst().orElse(null);
        for (EmailChangeRequest old : active) {
            if (old.getLastSentAt() != null
                    && old.getLastSentAt().plus(RESEND_COOLDOWN).isAfter(now)) {
                throw new ConflictException("EMAIL_CHANGE_COOLDOWN",
                        "Please wait before requesting another email verification");
            }
            if (old != current) {
                old.setStatus(old.getExpiresAt().isAfter(now) ? "CANCELLED" : "EXPIRED");
                old.setCancelledAt(now);
                requests.save(old);
            }
        }

        String rawToken = newToken();
        EmailChangeRequest request = current == null ? new EmailChangeRequest() : current;
        if (current == null) {
            request.setUserId(userId);
            request.setOrganizationId(user.getOrganizationId());
            request.setBranchId(branchId);
            request.setCurrentEmail(user.getEmail());
            request.setRequestedEmail(normalizedEmail);
            request.setRequestSource(source);
            request.setInitiatingAdminId(initiatingAdminId);
            request.setCreatedAt(now);
            request.setResendCount(0);
        } else {
            request.setResendCount(request.getResendCount() + 1);
        }
        request.setVerificationTokenHash(hashToken(rawToken));
        request.setExpiresAt(now.plus(REQUEST_LIFETIME));
        request.setStatus("PENDING");
        request.setLastSentAt(now);
        requests.save(request);

        Organization organization = user.getOrganizationId() == null ? null
                : organizations.findById(user.getOrganizationId()).orElseThrow(() ->
                        new ResourceNotFoundException("ORGANIZATION_NOT_FOUND", "Hospital not found"));
        String verificationUrl = tenantUrls.emailChangeVerificationUrl(
                organization == null ? null : organization.getSlug(), rawToken);
        String templateCode = initiatingAdminId == null ? "EMAIL_CHANGE_VERIFY" : "STAFF_EMAIL_CHANGE_NOTICE";
        Map<String, Object> parameters = initiatingAdminId == null
                ? Map.of("firstName", user.getFirstName(), "newEmail", normalizedEmail,
                        "verificationUrl", verificationUrl)
                : Map.of("firstName", user.getFirstName(), "newEmail", normalizedEmail,
                        "verificationUrl", verificationUrl, "initiatorName", adminName(initiatingAdminId));
        notifications.publish(new NotificationEvent(user.getOrganizationId(), branchId, userId, null,
                templateCode, "EMAIL", normalizedEmail, templateCode, parameters, null, null, now));
        request.setStatus("SENT");
        requests.save(request);

        audit.record(AuditService.AuditEntry.of("EMAIL_CHANGE",
                initiatingAdminId == null ? "EMAIL_CHANGE_REQUESTED" : "STAFF_EMAIL_CHANGE_REQUESTED",
                "User", userId).withOrganization(user.getOrganizationId()).withBranch(branchId));
        return new EmailChangeInitiationResponse(normalizedEmail, request.getExpiresAt());
    }

    @Transactional
    public EmailChangeVerificationResponse verify(String rawToken, String host) {
        if (rawToken == null || !rawToken.matches("[A-Za-z0-9_-]{32,128}")) {
            throw invalidToken();
        }
        String tokenHash = hashToken(rawToken);
        EmailChangeRequest candidate = requests.findByVerificationTokenHash(tokenHash)
                .orElseThrow(EmailChangeService::invalidToken);
        User user = users.findByIdForUpdate(candidate.getUserId()).orElseThrow(EmailChangeService::invalidToken);
        EmailChangeRequest request = requests.findByTokenHashForUpdate(tokenHash)
                .orElseThrow(EmailChangeService::invalidToken);
        if (!candidate.getUserId().equals(request.getUserId())) throw invalidToken();
        if (!ACTIVE_STATUSES.contains(request.getStatus()) || !request.getExpiresAt().isAfter(Instant.now())) {
            throw new ConflictException("EMAIL_CHANGE_TOKEN_INVALID",
                    "Email-change link is invalid, expired, or already used");
        }
        requireMatchingHost(request, host);
        if (!Objects.equals(user.getOrganizationId(), request.getOrganizationId())
                || !user.getEmail().equalsIgnoreCase(request.getCurrentEmail())
                || !"ACTIVE".equalsIgnoreCase(user.getAccountStatus())
                || credentials.findByUserId(user.getId()).isEmpty()) {
            throw new ConflictException("EMAIL_CHANGE_ACCOUNT_INACTIVE",
                    "This account can no longer complete the email change");
        }
        if (emailInUse(request.getRequestedEmail(), user)) {
            throw new ConflictException("USER_EMAIL_EXISTS",
                    "The requested email is now assigned to another account");
        }

        Instant now = Instant.now();
        String oldEmail = user.getEmail();
        user.setEmail(request.getRequestedEmail());
        user.setUpdatedAt(now);
        users.save(user);
        request.setStatus("COMPLETED");
        request.setVerifiedAt(now);
        request.setCompletedAt(now);
        requests.save(request);

        Map<String, Object> completed = Map.of("firstName", user.getFirstName(),
                "newEmail", request.getRequestedEmail());
        notifications.publish(new NotificationEvent(user.getOrganizationId(), request.getBranchId(),
                user.getId(), null, "EMAIL_CHANGE_COMPLETED", "EMAIL", request.getRequestedEmail(),
                "EMAIL_CHANGE_COMPLETED", completed, null, null, now));
        notifications.publish(new NotificationEvent(user.getOrganizationId(), request.getBranchId(),
                user.getId(), null, "EMAIL_CHANGE_OLD_NOTICE", "EMAIL", oldEmail,
                "EMAIL_CHANGE_OLD_NOTICE", Map.of("firstName", user.getFirstName(), "oldEmail", oldEmail,
                        "newEmail", request.getRequestedEmail()), null, null, now));
        audit.record(AuditService.AuditEntry.of("EMAIL_CHANGE", "EMAIL_CHANGE_COMPLETED", "User", user.getId())
                .withOrganization(user.getOrganizationId()).withBranch(request.getBranchId()));
        return new EmailChangeVerificationResponse(request.getRequestedEmail());
    }

    @Transactional(readOnly = true)
    public String pendingEmail(UUID userId) {
        return requests.findFirstByUserIdAndStatusInOrderByCreatedAtDesc(userId, ACTIVE_STATUSES)
                .filter(request -> request.getExpiresAt().isAfter(Instant.now()))
                .map(request -> request.getRequestedEmail()).orElse(null);
    }

    private boolean emailInUse(String email, User owner) {
        List<User> matches = owner.getOrganizationId() == null
                ? users.findTop2ByEmailIgnoreCaseAndOrganizationIdIsNull(email)
                : users.findTop2ByEmailIgnoreCaseAndOrganizationId(email, owner.getOrganizationId());
        return matches.stream().anyMatch(existing -> !existing.getId().equals(owner.getId()));
    }

    private String adminName(UUID adminId) {
        return users.findById(adminId).map(admin -> (admin.getFirstName() + " " + admin.getLastName()).trim())
                .filter(name -> !name.isBlank()).orElse("Your hospital administrator");
    }

    private void requireMatchingHost(EmailChangeRequest request, String host) {
        TenantHostResolver.HostResolution resolution = tenantHosts.classify(host);
        boolean matches = request.getOrganizationId() == null
                ? resolution.type() == TenantHostResolver.HostType.PLATFORM
                : resolution.type() == TenantHostResolver.HostType.TENANT
                        && request.getOrganizationId().equals(resolution.organizationId());
        if (!matches) throw invalidToken();
    }

    private static ResourceNotFoundException invalidToken() {
        return new ResourceNotFoundException("EMAIL_CHANGE_TOKEN_INVALID",
                "Email-change verification link is invalid or unavailable");
    }

    private static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String hashToken(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
