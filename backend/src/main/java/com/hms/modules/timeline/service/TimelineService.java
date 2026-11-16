package com.hms.modules.timeline.service;

import com.hms.modules.hospitalurl.entity.HospitalUrl;
import com.hms.modules.hospitalurl.repository.HospitalUrlRepository;
import com.hms.modules.onboarding.entity.BranchOnboarding;
import com.hms.modules.onboarding.repository.BranchOnboardingRepository;
import com.hms.modules.subscription.entity.SubscriptionActivation;
import com.hms.modules.subscription.repository.SubscriptionActivationRepository;
import com.hms.modules.subscription.repository.SubscriptionRepository;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.modules.notification.entity.Notification;
import com.hms.modules.notification.entity.NotificationLog;
import com.hms.modules.notification.repository.NotificationRepository;
import com.hms.modules.notification.repository.NotificationLogRepository;
import org.springframework.data.domain.PageRequest;
import com.hms.modules.timeline.entity.HospitalRegistrationStep;
import com.hms.modules.timeline.entity.BranchSetupStep;
import com.hms.modules.timeline.entity.UnifiedAuditEvent;
import com.hms.modules.timeline.repository.HospitalRegistrationStepRepository;
import com.hms.modules.timeline.repository.BranchSetupStepRepository;
import com.hms.modules.timeline.repository.UnifiedAuditEventRepository;
import com.hms.modules.audit.entity.AuditLog;
import com.hms.modules.audit.repository.AuditLogRepository;
import com.hms.security.AuthorizationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.HashMap;
import java.util.ArrayList;

@Service
public class TimelineService {

    private final HospitalRegistrationStepRepository registrationSteps;
    private final BranchSetupStepRepository branchSetupSteps;
    private final UnifiedAuditEventRepository unifiedAudit;
    private final HospitalUrlRepository urlRepository;
    private final BranchOnboardingRepository branchOnboarding;
    private final SubscriptionActivationRepository subscriptionActivations;
    private final SubscriptionRepository subscriptions;
    private final AuditLogRepository auditLogs;
    private final AuthorizationService authorization;
    private final BranchRepository branches;
    private final NotificationRepository notifications;
    private final NotificationLogRepository notificationLogs;

    public TimelineService(HospitalRegistrationStepRepository registrationSteps,
                           BranchSetupStepRepository branchSetupSteps,
                           UnifiedAuditEventRepository unifiedAudit,
                           HospitalUrlRepository urlRepository,
                           BranchOnboardingRepository branchOnboarding,
                           SubscriptionActivationRepository subscriptionActivations,
                           SubscriptionRepository subscriptions,
                           AuditLogRepository auditLogs,
                           AuthorizationService authorization, BranchRepository branches,
                           NotificationRepository notifications, NotificationLogRepository notificationLogs) {
        this.registrationSteps = registrationSteps;
        this.branchSetupSteps = branchSetupSteps;
        this.unifiedAudit = unifiedAudit;
        this.urlRepository = urlRepository;
        this.branchOnboarding = branchOnboarding;
        this.subscriptionActivations = subscriptionActivations;
        this.subscriptions = subscriptions;
        this.auditLogs = auditLogs;
        this.authorization = authorization;
        this.branches = branches;
        this.notifications = notifications;
        this.notificationLogs = notificationLogs;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getHospitalRegistrationTimeline(UUID hospitalId) {
        authorization.requireRole("SUPER_ADMIN");
        List<Map<String, Object>> timeline = new ArrayList<>();
        List<HospitalRegistrationStep> steps = registrationSteps.findByOrganizationIdOrderByStepNumberAsc(hospitalId);
        for (HospitalRegistrationStep step : steps) {
            Map<String, Object> entry = new HashMap<>();
            entry.put("timeline", "01");
            entry.put("name", "Hospital Registration");
            entry.put("stepNumber", step.getStepNumber());
            entry.put("stepName", step.getStepName());
            entry.put("status", step.getStatus());
            entry.put("completedAt", step.getCompletedAt());
            entry.put("createdAt", step.getCreatedAt());
            timeline.add(entry);
        }
        return timeline;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getOwnerAccountTimeline(UUID organizationId) {
        authorization.requireRole("SUPER_ADMIN");
        List<Map<String, Object>> timeline = new ArrayList<>();
        var page = org.springframework.data.domain.PageRequest.of(0, 100);
        var logsPage = auditLogs.findByOrganizationId(organizationId, page);
        List<AuditLog> logs = logsPage.getContent();
        for (AuditLog log : logs) {
            if ("OWNER_REGISTERED".equals(log.getAction()) || "OWNER_PASSWORD_SETUP".equals(log.getAction())
                    || "OWNER_LOGIN".equals(log.getAction()) || "OWNER_CONFIRMATION_EMAIL".equals(log.getAction())) {
                Map<String, Object> entry = new HashMap<>();
                entry.put("timeline", "02");
                entry.put("name", "Owner Account");
                entry.put("action", log.getAction());
                entry.put("actorId", log.getUserId());
                entry.put("createdAt", log.getCreatedAt());
                entry.put("entityId", log.getEntityId());
                timeline.add(entry);
            }
        }
        return timeline;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getPrivateUrlTimeline(UUID hospitalId) {
        authorization.requireRole("SUPER_ADMIN");
        List<Map<String, Object>> timeline = new ArrayList<>();
        HospitalUrl url = urlRepository.findByOrganizationId(hospitalId).orElse(null);
        if (url != null) {
            Map<String, Object> entry = new HashMap<>();
            entry.put("timeline", "03");
            entry.put("name", "Private Hospital URL");
            entry.put("status", url.getStatus());
            entry.put("urlSlug", url.getUrlSlug());
            entry.put("fullUrl", url.getFullUrl());
            entry.put("reservedAt", url.getReservedAt());
            entry.put("activatedAt", url.getActivatedAt());
            entry.put("lockedAt", url.getLockedAt());
            entry.put("unlockedAt", url.getUnlockedAt());
            timeline.add(entry);
        }
        return timeline;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getBranchSetupAndApprovalTimeline(UUID branchId) {
        authorization.requireRole("SUPER_ADMIN");
        List<Map<String, Object>> timeline = new ArrayList<>();
        List<BranchSetupStep> steps = branchSetupSteps.findByBranchIdOrderByStepNumberAsc(branchId);
        for (BranchSetupStep step : steps) {
            Map<String, Object> entry = new HashMap<>();
            entry.put("timeline", "04");
            entry.put("name", "Branch Setup & Approval");
            entry.put("stepNumber", step.getStepNumber());
            entry.put("stepName", step.getStepName());
            entry.put("status", step.getStatus());
            entry.put("completedAt", step.getCompletedAt());
            timeline.add(entry);
        }
        BranchOnboarding onboarding = branchOnboarding.findByBranchId(branchId).stream().findFirst().orElse(null);
        if (onboarding != null) {
            Map<String, Object> entry = new HashMap<>();
            entry.put("timeline", "04");
            entry.put("name", "Branch Approval");
            entry.put("status", onboarding.getStatus());
            entry.put("visitStatus", onboarding.getVisitStatus());
            entry.put("visitCompletedAt", onboarding.getVisitCompletedAt());
            entry.put("waiverReason", onboarding.getWaiverReason());
            timeline.add(entry);
        }
        return timeline;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getEmailDeliveryTimeline(UUID organizationId) {
        authorization.requireRole("SUPER_ADMIN");
        List<Map<String, Object>> timeline = new ArrayList<>();
        for (Notification notification : notifications.findByOrganizationIdAndChannelOrderByCreatedAtDesc(
                organizationId, "EMAIL", PageRequest.of(0, 100))) {
            Map<String, Object> entry = new HashMap<>();
            entry.put("timeline", "05");
            entry.put("name", "Email Delivery");
            entry.put("notificationId", notification.getId());
            entry.put("eventType", notification.getEventType());
            entry.put("recipient", notification.getRecipient());
            entry.put("status", notification.getStatus());
            entry.put("attemptCount", notification.getAttemptCount());
            entry.put("scheduledAt", notification.getScheduledAt());
            entry.put("sentAt", notification.getSentAt());
            entry.put("lastError", notification.getLastError());
            entry.put("createdAt", notification.getCreatedAt());
            List<Map<String, Object>> attempts = new ArrayList<>();
            for (NotificationLog log : notificationLogs.search(organizationId, notification.getId(), PageRequest.of(0, 20)).getContent()) {
                Map<String, Object> attempt = new HashMap<>();
                attempt.put("attemptNumber", log.getAttemptNumber());
                attempt.put("status", log.getStatus());
                attempt.put("provider", log.getProviderName());
                attempt.put("providerMessageId", log.getProviderMessageId());
                attempt.put("responseCode", log.getResponseCode());
                attempt.put("attemptedAt", log.getAttemptedAt());
                attempts.add(attempt);
            }
            entry.put("attempts", attempts);
            timeline.add(entry);
        }
        return timeline;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getBranchSetupsForHospital(UUID organizationId) {
        authorization.requireRole("SUPER_ADMIN");
        List<Map<String, Object>> timeline = new ArrayList<>();
        branches.findByOrganizationIdOrderByNameAsc(organizationId).forEach(branch ->
                timeline.addAll(getBranchSetupAndApprovalTimeline(branch.getId())));
        return timeline;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getSubscriptionAndAdminActivationTimeline(UUID organizationId) {
        authorization.requireRole("SUPER_ADMIN");
        List<Map<String, Object>> timeline = new ArrayList<>();
        List<SubscriptionActivation> activations = subscriptionActivations.findByOrganizationId(organizationId);
        for (SubscriptionActivation activation : activations) {
            Map<String, Object> entry = new HashMap<>();
            entry.put("timeline", "06");
            entry.put("name", "Subscription & Admin Activation");
            entry.put("subscriptionId", activation.getSubscriptionId());
            entry.put("activatedByUserId", activation.getActivatedByUserId());
            entry.put("activatedAt", activation.getActivatedAt());
            entry.put("firstLoginAt", activation.getFirstLoginAt());
            entry.put("createdAt", activation.getCreatedAt());
            timeline.add(entry);
        }
        return timeline;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getUnifiedAuditEvents(UUID organizationId, UUID branchId, UUID actorId,
                                                           UUID correlationId, Integer page, Integer size) {
        authorization.requireRole("SUPER_ADMIN");
        List<UnifiedAuditEvent> events;
        if (organizationId != null) {
            events = unifiedAudit.findByOrganizationIdOrderByCreatedAtDesc(organizationId);
        } else if (branchId != null) {
            events = unifiedAudit.findByBranchIdOrderByCreatedAtDesc(branchId);
        } else if (actorId != null) {
            events = unifiedAudit.findByActorIdOrderByCreatedAtDesc(actorId);
        } else if (correlationId != null) {
            events = unifiedAudit.findByCorrelationIdOrderByCreatedAtDesc(correlationId);
        } else {
            events = List.of();
        }
        events = events.stream()
                .filter(event -> branchId == null || branchId.equals(event.getBranchId()))
                .filter(event -> actorId == null || actorId.equals(event.getActorId()))
                .filter(event -> correlationId == null || correlationId.equals(event.getCorrelationId()))
                .toList();
        List<Map<String, Object>> result = new ArrayList<>();
        int from = (page != null && page > 0 ? (page - 1) * (size != null ? size : 20) : 0);
        int to = Math.min(from + (size != null ? size : 20), events.size());
        for (int i = from; i < to; i++) {
            UnifiedAuditEvent event = events.get(i);
            Map<String, Object> entry = new HashMap<>();
            entry.put("id", event.getId());
            entry.put("correlationId", event.getCorrelationId());
            entry.put("organizationId", event.getOrganizationId());
            entry.put("branchId", event.getBranchId());
            entry.put("actorId", event.getActorId());
            entry.put("actorRole", event.getActorRole());
            entry.put("action", event.getAction());
            entry.put("module", event.getModule());
            entry.put("entityType", event.getEntityType());
            entry.put("entityId", event.getEntityId());
            entry.put("outcome", event.getOutcome());
            entry.put("createdAt", event.getCreatedAt());
            result.add(entry);
        }
        return result;
    }

    @Transactional
    public void recordStep(UUID organizationId, UUID branchId, Integer stepNumber, String stepName, String status) {
        authorization.requireRole("SUPER_ADMIN");
        Instant now = Instant.now();
        if (organizationId != null) {
            HospitalRegistrationStep step = new HospitalRegistrationStep();
            step.setOrganizationId(organizationId);
            step.setStepNumber(stepNumber);
            step.setStepName(stepName);
            step.setStatus(status);
            if ("COMPLETED".equals(status)) step.setCompletedAt(now);
            registrationSteps.save(step);
        }
        if (branchId != null) {
            BranchSetupStep step = new BranchSetupStep();
            step.setBranchId(branchId);
            step.setStepNumber(stepNumber);
            step.setStepName(stepName);
            step.setStatus(status);
            if ("COMPLETED".equals(status)) step.setCompletedAt(now);
            branchSetupSteps.save(step);
        }
    }

    @Transactional
    public void recordUnifiedAudit(UUID correlationId, UUID organizationId, UUID branchId, UUID actorId,
                                   String actorRole, String action, String module, String entityType,
                                   UUID entityId, String oldValues, String newValues, String outcome) {
        authorization.requireRole("SUPER_ADMIN");
        UnifiedAuditEvent event = new UnifiedAuditEvent();
        event.setCorrelationId(correlationId);
        event.setOrganizationId(organizationId);
        event.setBranchId(branchId);
        event.setActorId(actorId);
        event.setActorRole(actorRole);
        event.setAction(action);
        event.setModule(module);
        event.setEntityType(entityType);
        event.setEntityId(entityId);
        event.setOldValues(oldValues);
        event.setNewValues(newValues);
        event.setOutcome(outcome);
        event.setCreatedAt(Instant.now());
        unifiedAudit.save(event);
    }
}
