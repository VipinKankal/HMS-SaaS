package com.hms.modules.notification.service;

import com.hms.modules.notification.service.NotificationDeliveryService.DeliveryOutcome;

import com.hms.common.pagination.PropertyPaths;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.notification.dto.request.NotificationRequest;
import com.hms.modules.notification.dto.request.NotificationTemplateRequest;
import com.hms.modules.notification.dto.response.NotificationLogResponse;
import com.hms.modules.notification.dto.response.NotificationResponse;
import com.hms.modules.notification.dto.response.NotificationTemplateResponse;
import com.hms.modules.notification.entity.Notification;
import com.hms.modules.notification.entity.NotificationLog;
import com.hms.modules.notification.entity.NotificationTemplate;
import com.hms.modules.notification.event.NotificationEvent;
import com.hms.modules.notification.mapper.NotificationMapper;
import com.hms.modules.notification.repository.NotificationLogRepository;
import com.hms.modules.notification.repository.NotificationRepository;
import com.hms.modules.notification.repository.NotificationTemplateRepository;
/**
 * Authorized notification management plus system-triggered enqueue. Tenant scope is always derived
 * from the authenticated identity or the originating business event, never from client input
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

    public NotificationService(NotificationRepository repository,
                               NotificationLogRepository logRepository,
                               NotificationTemplateRepository templateRepository,
                               NotificationTemplateRenderer renderer,
                               NotificationDispatchService dispatchService,
                               AuthorizationService authorizationService,
                               AuditService auditService) {
        this.repository = repository;
        this.logRepository = logRepository;
        this.templateRepository = templateRepository;
        this.renderer = renderer;
        this.dispatchService = dispatchService;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional
    public NotificationResponse create(NotificationRequest request) {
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
     * Persists the durable queue in the caller's transaction, or creates a transaction for standalone events.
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
    public PageResponse<NotificationResponse> list(UUID userId, String status, int page, int size) {
        UUID organizationId = authorizationService.requireOrganizationId();
        var pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, PropertyPaths.path(Notification::getCreatedAt)));
        return PageResponse.from(repository.search(organizationId, userId, blankToNull(status), pageable),
                NotificationMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public NotificationResponse get(UUID id) {
        Notification notification = require(id);
        authorizationService.requireOrganizationMatch(notification.getOrganizationId());
        return NotificationMapper.toResponse(notification);
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationLogResponse> listLogs(UUID notificationId, int page, int size) {
        UUID organizationId = authorizationService.requireOrganizationId();
        var pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, PropertyPaths.path(NotificationLog::getAttemptedAt)));
        return PageResponse.from(logRepository.search(organizationId, notificationId, pageable),
                NotificationMapper::toLogResponse);
    }

    @Transactional
    public NotificationResponse markRead(UUID id) {
        Notification notification = require(id);
        authorizationService.requireOrganizationMatch(notification.getOrganizationId());
        if (notification.getReadAt() == null) {
            Instant now = Instant.now();
            notification.setReadAt(now);
            notification.setUpdatedAt(now);
            repository.save(notification);
            auditService.record(AuditService.AuditEntry.of(
                    AUDIT_MODULE, "NOTIFICATION_READ", AUDIT_ENTITY_TYPE, notification.getId()));
        }
        return NotificationMapper.toResponse(notification);
    }

    @Transactional
    public int markAllRead() {
        UUID organizationId = authorizationService.requireOrganizationId();
        Instant now = Instant.now();
        int updated = repository.markAllRead(organizationId, now);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "NOTIFICATION_READ_ALL", AUDIT_ENTITY_TYPE, organizationId));
        return updated;
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationTemplateResponse> listTemplates(int page, int size) {
        UUID organizationId = authorizationService.requireOrganizationId();
        var pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, PropertyPaths.path(NotificationTemplate::getCreatedAt)));
        return PageResponse.from(templateRepository.search(organizationId, pageable),
                NotificationMapper::toTemplateResponse);
    }

    @Transactional
    public NotificationTemplateResponse createTemplate(NotificationTemplateRequest request) {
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
                ? "ACTIVE" : request.status().trim().toUpperCase(Locale.ROOT));
        template.setCreatedAt(now);
        template.setUpdatedAt(now);
        NotificationTemplate saved = templateRepository.save(template);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "NOTIFICATION_TEMPLATE_CREATE", "NotificationTemplate", saved.getId()));
        return NotificationMapper.toTemplateResponse(saved);
    }

    @Transactional
    public NotificationTemplateResponse updateTemplate(UUID id, NotificationTemplateRequest request) {
        UUID organizationId = authorizationService.requireOrganizationId();
        NotificationTemplate template = templateRepository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException("NOTIFICATION_TEMPLATE_NOT_FOUND", "Notification template not found"));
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
        Instant now = Instant.now();
        String normalizedChannel = channel == null || channel.isBlank()
                ? DEFAULT_CHANNEL : channel.toUpperCase(Locale.ROOT);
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
            NotificationTemplate template = templateRepository.findActive(templateCode, normalizedChannel, organizationId)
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
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException("NOTIFICATION_NOT_FOUND", "Notification not found"));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
