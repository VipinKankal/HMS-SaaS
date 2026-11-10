package com.hms.modules.notification.service;

import com.hms.modules.notification.service.NotificationDeliveryService.DeliveryOutcome;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.sql.Timestamp;
import java.util.Locale;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.security.AuthenticatedUser;
import com.hms.modules.notification.dto.request.NotificationRequest;
import com.hms.modules.notification.dto.request.NotificationTemplateRequest;
import com.hms.modules.notification.dto.response.NotificationLogResponse;
import com.hms.modules.notification.dto.response.NotificationResponse;
import com.hms.modules.notification.dto.response.NotificationTemplateResponse;
import com.hms.modules.notification.entity.Notification;
import com.hms.modules.notification.entity.NotificationTemplate;
import com.hms.modules.notification.event.NotificationEvent;
import com.hms.modules.notification.mapper.NotificationMapper;
import com.hms.modules.notification.repository.NotificationLogRepository;
import com.hms.modules.notification.repository.NotificationRepository;
import com.hms.modules.notification.repository.NotificationTemplateRepository;

/**
 * Authorized notification management plus system-triggered enqueue. Tenant
 * scope is always derived
 * from the authenticated identity or the originating business event, never from
 * client input
 * (spec 7, 8, 9).
 */
@Service
public class NotificationService {

    private static final String AUDIT_MODULE = "NOTIFICATION";
    private static final String AUDIT_ENTITY_TYPE = "Notification";
    private static final String STATUS_PENDING = "PENDING";
    private static final String STATUS_SENT = "SENT";
    private static final String STATUS_FAILED = "FAILED";
    private static final String STATUS_CANCELLED = "CANCELLED";
    private static final String DEFAULT_CHANNEL = "IN_APP";
    private static final int DEFAULT_MAX_ATTEMPTS = 3;

    private final NotificationRepository repository;
    private final NotificationLogRepository logRepository;
    private final NotificationTemplateRepository templateRepository;
    private final NotificationTemplateRenderer renderer;
    private final NotificationDispatchService dispatchService;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final JdbcTemplate jdbcTemplate;

    public NotificationService(NotificationRepository repository,
            NotificationLogRepository logRepository,
            NotificationTemplateRepository templateRepository,
            NotificationTemplateRenderer renderer,
            NotificationDispatchService dispatchService,
            AuthorizationService authorizationService,
            AuditService auditService,
            JdbcTemplate jdbcTemplate) {
        this.repository = repository;
        this.logRepository = logRepository;
        this.templateRepository = templateRepository;
        this.renderer = renderer;
        this.dispatchService = dispatchService;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public NotificationResponse create(NotificationRequest request) {
        authorizationService.requirePermission("NOTIFICATION_SEND");
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.currentUserOptional()
                .flatMap(user -> user.branch()).orElse(null);
        Notification notification = build(organizationId, branchId, request.userId(), request.patientId(),
                request.eventType(), request.channel(), request.title(), request.body(),
                request.templateCode(), request.templateParams(), request.recipient(), request.scheduledAt());
        Notification saved = repository.save(notification);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "NOTIFICATION_CREATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return NotificationMapper.toResponse(saved);
    }

    /**
     * Persists the durable queue in the caller's transaction, or creates a
     * transaction for standalone events.
     */
    @Transactional
    public UUID enqueue(NotificationEvent event) {
        if (event.organizationId() == null) {
            throw new IllegalArgumentException("organizationId is required to enqueue a notification");
        }
        Notification notification = build(event.organizationId(), event.branchId(), event.userId(),
                event.patientId(), event.eventType(), event.channel(), event.title(), event.body(),
                event.templateCode(), event.templateParams(), event.recipient(), event.scheduledAt());
        return repository.save(notification).getId();
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> list(UUID userId, String status, boolean unreadOnly, int page, int size) {
        Optional<AuthenticatedUser> currentUser = authorizationService.currentUserOptional();
        if (isPlatformSuperAdmin(currentUser)) {
            UUID recipientId = authorizationService.currentUserId();
            if (userId != null && !userId.equals(recipientId)) {
                throw new com.hms.common.exception.AuthorizationException(
                        "NOTIFICATION_RECIPIENT_ACCESS_DENIED",
                        "Notifications can only be listed for the authenticated user");
            }
            var pageable = PageRequests.of(page, size);
            return PageResponse.from(
                    repository.searchPlatformUser(recipientId, blankToNull(status), unreadOnly, pageable),
                    NotificationMapper::toResponse);
        }
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID recipientId = authorizationService.currentUserId();
        if (userId != null && !userId.equals(recipientId)) {
            throw new com.hms.common.exception.AuthorizationException(
                    "NOTIFICATION_RECIPIENT_ACCESS_DENIED",
                    "Notifications can only be listed for the authenticated user");
        }
        UUID branchId = inboxBranchScope(currentUser);
        String scopeKey = branchScopeKey(branchId);
        UUID effectiveUserId = userId == null ? recipientId : userId;
        var pageable = PageRequests.of(page, size);
        var notifications = repository.search(organizationId, effectiveUserId, branchId, recipientId, scopeKey,
                blankToNull(status), unreadOnly, pageable);
        Map<UUID, Instant> broadcastReadAt = recipientReadStates(organizationId, recipientId,
                notifications.getContent());
        return PageResponse.from(notifications, notification -> NotificationMapper.toResponse(notification,
                notification.getUserId() == null && notification.getRecipient() == null
                        ? broadcastReadAt.get(notification.getId())
                        : notification.getReadAt()));
    }

    /** Backwards-compatible overload for existing service consumers. */
    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> list(UUID userId, String status, int page, int size) {
        return list(userId, status, false, page, size);
    }

    @Transactional(readOnly = true)
    public long unreadCount() {
        if (isPlatformSuperAdmin(authorizationService.currentUserOptional())) {
            return repository.countUnreadForPlatformUser(authorizationService.currentUserId());
        }
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID userId = authorizationService.currentUserId();
        UUID branchId = inboxBranchScope(authorizationService.currentUserOptional());
        return repository.countUnreadInInbox(organizationId, userId, branchId, branchScopeKey(branchId));
    }

    /**
     * Persist a monotonic per-recipient inbox cursor. New notifications after this
     * DB timestamp remain visible.
     */
    @Transactional
    public Instant clearAll() {
        if (isPlatformSuperAdmin(authorizationService.currentUserOptional())) {
            UUID userId = authorizationService.currentUserId();
            Instant clearedBefore = jdbcTemplate.queryForObject("select clock_timestamp()", Instant.class);
            jdbcTemplate.update(
                    """
                            insert into notification_inbox_state
                                (id, organization_id, user_id, scope_key, cleared_before, created_at, updated_at)
                            select gen_random_uuid(), n.organization_id, ?, 'PLATFORM', ?, ?, ?
                            from (select distinct organization_id from notifications
                                  where user_id = ? and organization_id is not null) n
                            where true
                            on conflict (organization_id, user_id, scope_key)
                            do update set cleared_before = greatest(notification_inbox_state.cleared_before, excluded.cleared_before),
                                          updated_at = excluded.updated_at
                            """,
                    userId, Timestamp.from(clearedBefore), Timestamp.from(clearedBefore),
                    Timestamp.from(clearedBefore), userId);
            auditService.record(AuditService.AuditEntry.of(
                    AUDIT_MODULE, "NOTIFICATION_CLEAR_ALL", AUDIT_ENTITY_TYPE, userId));
            return clearedBefore;
        }
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID userId = authorizationService.currentUserId();
        UUID branchId = inboxBranchScope(authorizationService.currentUserOptional());
        String scopeKey = branchScopeKey(branchId);
        Instant clearedBefore = jdbcTemplate.queryForObject(
                """
                        insert into notification_inbox_state
                            (id, organization_id, user_id, scope_key, cleared_before, created_at, updated_at)
                        values (?, ?, ?, ?, clock_timestamp(), clock_timestamp(), clock_timestamp())
                        on conflict (organization_id, user_id, scope_key)
                        do update set cleared_before = greatest(notification_inbox_state.cleared_before, excluded.cleared_before),
                                      updated_at = clock_timestamp()
                        returning cleared_before
                        """,
                Instant.class, UUID.randomUUID(), organizationId, userId, scopeKey);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "NOTIFICATION_CLEAR_ALL", AUDIT_ENTITY_TYPE, userId));
        return clearedBefore;
    }

    /**
     * Hide one inbox item for only the authenticated recipient; keep the underlying
     * event intact.
     */
    @Transactional
    public void clearOne(UUID id) {
        Notification notification = require(id);
        if (!isPlatformSuperAdmin(authorizationService.currentUserOptional())) {
            authorizationService.requireOrganizationMatch(notification.getOrganizationId());
        }
        requireInboxVisible(notification);
        UUID userId = authorizationService.currentUserId();
        if (repository.clearForRecipient(notification.getId(), userId) > 0) {
            auditService.record(AuditService.AuditEntry.of(
                    AUDIT_MODULE, "NOTIFICATION_CLEAR", AUDIT_ENTITY_TYPE, notification.getId()));
        }
    }

    @Transactional(readOnly = true)
    public NotificationResponse get(UUID id) {
        Notification notification = require(id);
        if (!isPlatformSuperAdmin(authorizationService.currentUserOptional())) {
            authorizationService.requireOrganizationMatch(notification.getOrganizationId());
        }
        requireInboxVisible(notification);
        if (notification.getUserId() == null && notification.getRecipient() == null) {
            Instant readAt = repository.findRecipientReadAt(notification.getOrganizationId(),
                    authorizationService.currentUserId(), notification.getId());
            return NotificationMapper.toResponse(notification, readAt);
        }
        return NotificationMapper.toResponse(notification, notification.getReadAt());
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationLogResponse> listLogs(UUID notificationId, int page, int size) {
        authorizationService.requirePermission("NOTIFICATION_VIEW");
        UUID organizationId = authorizationService.requireOrganizationId();
        var pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, "attemptedAt"));
        return PageResponse.from(logRepository.search(organizationId, notificationId, pageable),
                NotificationMapper::toLogResponse);
    }

    @Transactional
    public NotificationResponse markRead(UUID id) {
        Notification notification = require(id);
        if (!isPlatformSuperAdmin(authorizationService.currentUserOptional())) {
            authorizationService.requireOrganizationMatch(notification.getOrganizationId());
        }
        requireInboxVisible(notification);
        UUID userId = authorizationService.currentUserId();
        if (notification.getUserId() == null && notification.getRecipient() == null) {
            if (repository.findRecipientReadAt(notification.getOrganizationId(), userId,
                    notification.getId()) == null) {
                repository.markBroadcastRead(notification.getOrganizationId(), userId, notification.getId(),
                        Instant.now());
                auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "NOTIFICATION_READ", AUDIT_ENTITY_TYPE, notification.getId()));
            }
            return NotificationMapper.toResponse(notification,
                    repository.findRecipientReadAt(notification.getOrganizationId(), userId, notification.getId()));
        }
        if (notification.getReadAt() == null) {
            Instant now = Instant.now();
            notification.setReadAt(now);
            notification.setUpdatedAt(now);
            repository.save(notification);
            auditService.record(AuditService.AuditEntry.of(
                    AUDIT_MODULE, "NOTIFICATION_READ", AUDIT_ENTITY_TYPE, notification.getId()));
        }
        return NotificationMapper.toResponse(notification, notification.getReadAt());
    }

    @Transactional
    public int markAllRead() {
        if (isPlatformSuperAdmin(authorizationService.currentUserOptional())) {
            UUID userId = authorizationService.currentUserId();
            int updated = repository.markAllReadForPlatformUser(userId, Instant.now());
            auditService.record(AuditService.AuditEntry.of(
                    AUDIT_MODULE, "NOTIFICATION_READ_ALL", AUDIT_ENTITY_TYPE, userId));
            return updated;
        }
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID userId = authorizationService.currentUserId();
        UUID branchId = inboxBranchScope(authorizationService.currentUserOptional());
        Instant now = Instant.now();
        String scopeKey = branchScopeKey(branchId);
        int updated = repository.markAllRead(organizationId, userId, branchId, scopeKey, now);
        updated += repository.markAllBroadcastRead(organizationId, userId, branchId, scopeKey, now);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "NOTIFICATION_READ_ALL", AUDIT_ENTITY_TYPE, userId));
        return updated;
    }

    private static String branchScopeKey(UUID branchId) {
        return branchId == null ? "ORG" : branchId.toString();
    }

    /**
     * Hospital Owners are authorized across their organization; staff remain
     * branch-scoped.
     */
    private static UUID inboxBranchScope(Optional<AuthenticatedUser> user) {
        if (user.filter(value -> value.hasRole("HOSPITAL_OWNER")).isPresent())
            return null;
        return user.flatMap(value -> value.branch()).orElse(null);
    }

    private static boolean isPlatformSuperAdmin(Optional<AuthenticatedUser> user) {
        return user.filter(value -> value.hasRole("SUPER_ADMIN") && value.organization().isEmpty()).isPresent();
    }

    private Map<UUID, Instant> recipientReadStates(UUID organizationId, UUID userId,
            List<Notification> notifications) {
        List<UUID> broadcastIds = notifications.stream()
                .filter(notification -> notification.getUserId() == null && notification.getRecipient() == null)
                .map(notification -> notification.getId()).toList();
        if (broadcastIds.isEmpty())
            return Map.of();
        Map<UUID, Instant> readAtByNotification = new HashMap<>();
        for (Object[] row : repository.findRecipientReadStates(organizationId, userId, broadcastIds)) {
            UUID notificationId = (UUID) row[0];
            Object value = row[1];
            Instant readAt = value instanceof Instant instant ? instant
                    : value instanceof java.sql.Timestamp timestamp ? timestamp.toInstant() : null;
            if (readAt != null)
                readAtByNotification.put(notificationId, readAt);
        }
        return readAtByNotification;
    }

    private void requireInboxVisible(Notification notification) {
        UUID userId = authorizationService.currentUserId();
        if (isPlatformSuperAdmin(authorizationService.currentUserOptional())) {
            if (!repository.isVisibleForPlatformUser(notification.getId(), userId)) {
                throw new ResourceNotFoundException("NOTIFICATION_NOT_FOUND", "Notification not found");
            }
            return;
        }
        UUID branchId = inboxBranchScope(authorizationService.currentUserOptional());
        if (!repository.isVisibleInInbox(notification.getId(), notification.getOrganizationId(), userId,
                branchId, branchScopeKey(branchId))) {
            throw new ResourceNotFoundException("NOTIFICATION_NOT_FOUND", "Notification not found");
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationTemplateResponse> listTemplates(int page, int size) {
        authorizationService.requirePermission("NOTIFICATION_VIEW");
        UUID organizationId = authorizationService.requireOrganizationId();
        var pageable = PageRequests.of(page, size,
            Sort.by(Sort.Direction.DESC, "createdAt"));
        return PageResponse.from(templateRepository.search(organizationId, pageable),
                NotificationMapper::toTemplateResponse);
    }

    @Transactional
    public NotificationTemplateResponse createTemplate(NotificationTemplateRequest request) {
        authorizationService.requirePermission("NOTIFICATION_SEND");
        UUID organizationId = authorizationService.requireOrganizationId();
        if (request.code() == null || request.code().isBlank()) {
            throw new BusinessValidationException("NOTIFICATION_TEMPLATE_CODE_REQUIRED",
                    "Template code is required");
        }
        if (request.channel() == null || request.channel().isBlank()) {
            throw new BusinessValidationException("NOTIFICATION_TEMPLATE_CHANNEL_REQUIRED",
                    "Template channel is required");
        }
        Instant now = Instant.now();
        NotificationTemplate template = new NotificationTemplate();
        template.setOrganizationId(organizationId);
        template.setCode(request.code().trim());
        template.setChannel(request.channel().trim().toUpperCase(Locale.ROOT));
        template.setSubjectTemplate(request.subjectTemplate());
        template.setBodyTemplate(request.bodyTemplate());
        template.setLanguageCode(request.languageCode());
        template.setStatus(request.status() == null || request.status().isBlank()
                ? "ACTIVE"
                : request.status().trim().toUpperCase(Locale.ROOT));
        template.setCreatedAt(now);
        template.setUpdatedAt(now);
        NotificationTemplate saved = templateRepository.save(template);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "NOTIFICATION_TEMPLATE_CREATE", "NotificationTemplate", saved.getId()));
        return NotificationMapper.toTemplateResponse(saved);
    }

    @Transactional
    public NotificationTemplateResponse updateTemplate(UUID id, NotificationTemplateRequest request) {
        authorizationService.requirePermission("NOTIFICATION_SEND");
        UUID organizationId = authorizationService.requireOrganizationId();
        NotificationTemplate template = templateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("NOTIFICATION_TEMPLATE_NOT_FOUND",
                        "Notification template not found"));
        if (template.getOrganizationId() != null && !template.getOrganizationId().equals(organizationId)) {
            throw new ResourceNotFoundException("NOTIFICATION_TEMPLATE_NOT_FOUND", "Notification template not found");
        }
        if (request.code() != null && !request.code().isBlank()) {
            template.setCode(request.code().trim());
        }
        if (request.channel() != null && !request.channel().isBlank()) {
            template.setChannel(request.channel().trim().toUpperCase(Locale.ROOT));
        }
        if (request.subjectTemplate() != null) {
            template.setSubjectTemplate(request.subjectTemplate());
        }
        if (request.bodyTemplate() != null) {
            template.setBodyTemplate(request.bodyTemplate());
        }
        if (request.languageCode() != null) {
            template.setLanguageCode(request.languageCode());
        }
        if (request.status() != null && !request.status().isBlank()) {
            template.setStatus(request.status().trim().toUpperCase(Locale.ROOT));
        }
        template.setUpdatedAt(Instant.now());
        NotificationTemplate saved = templateRepository.save(template);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "NOTIFICATION_TEMPLATE_UPDATE", "NotificationTemplate", saved.getId()));
        return NotificationMapper.toTemplateResponse(saved);
    }

    @Transactional
    public NotificationResponse cancel(UUID id) {
        authorizationService.requirePermission("NOTIFICATION_SEND");
        Notification notification = require(id);
        authorizationService.requireOrganizationMatch(notification.getOrganizationId());
        if (!STATUS_PENDING.equals(notification.getStatus())) {
            throw new ConflictException("NOTIFICATION_NOT_CANCELLABLE",
                    "Only a pending notification can be cancelled");
        }
        notification.setStatus(STATUS_CANCELLED);
        notification.setUpdatedAt(Instant.now());
        Notification saved = repository.save(notification);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "NOTIFICATION_CANCEL", AUDIT_ENTITY_TYPE, saved.getId()));
        return NotificationMapper.toResponse(saved);
    }

    public DeliveryOutcome dispatch(UUID id) {
        authorizationService.requirePermission("NOTIFICATION_SEND");
        Notification notification = require(id);
        authorizationService.requireOrganizationMatch(notification.getOrganizationId());
        if (STATUS_SENT.equals(notification.getStatus()) || STATUS_FAILED.equals(notification.getStatus())
                || STATUS_CANCELLED.equals(notification.getStatus())) {
            throw new ConflictException("NOTIFICATION_NOT_DISPATCHABLE",
                    "The notification is not in a dispatchable state");
        }
        return dispatchService.dispatchOne(id);
    }

    private Notification build(UUID organizationId, UUID branchId, UUID userId, UUID patientId,
            String eventType, String channel, String title, String body,
            String templateCode, java.util.Map<String, Object> templateParams,
            String recipient, Instant scheduledAt) {
        // Inbox cursors use database time, so creation must use the same clock.
        Instant now = jdbcTemplate.queryForObject("select clock_timestamp()", Instant.class);
        String normalizedChannel = channel == null || channel.isBlank()
                ? DEFAULT_CHANNEL
                : channel.toUpperCase(Locale.ROOT);
        Notification notification = new Notification();
        notification.setOrganizationId(organizationId);
        notification.setBranchId(branchId);
        notification.setUserId(userId);
        notification.setPatientId(patientId);
        notification.setEventType(eventType);
        notification.setChannel(normalizedChannel);
        notification.setRecipient(recipient);
        notification.setScheduledAt(scheduledAt);
        notification.setStatus(STATUS_PENDING);
        notification.setAttemptCount(0);
        notification.setMaxAttempts(DEFAULT_MAX_ATTEMPTS);
        notification.setCreatedAt(now);
        notification.setUpdatedAt(now);

        if (templateCode != null && !templateCode.isBlank()) {
            NotificationTemplate template = templateRepository
                    .findActive(templateCode, normalizedChannel, organizationId)
                    .orElseGet(() -> templateRepository.findActive(templateCode, normalizedChannel, null)
                            .orElseThrow(() -> new ResourceNotFoundException("NOTIFICATION_TEMPLATE_NOT_FOUND",
                                    "Notification template not found")));
            var payload = renderer.render(template, templateParams);
            notification.setTemplateId(template.getId());
            notification.setTitle(payload.title());
            notification.setBody(payload.body());
        } else {
            notification.setTitle(title);
            notification.setBody(body);
        }
        return notification;
    }

    private Notification require(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("NOTIFICATION_NOT_FOUND", "Notification not found"));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
