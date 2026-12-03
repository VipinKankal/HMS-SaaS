package com.hms.modules.email.service;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.email.entity.EmailOutbox;
import com.hms.modules.email.entity.EmailDeliveryAttempt;
import com.hms.modules.email.repository.EmailOutboxRepository;
import com.hms.modules.email.repository.EmailDeliveryAttemptRepository;
import com.hms.modules.notification.entity.NotificationTemplate;
import com.hms.modules.notification.repository.NotificationTemplateRepository;
import com.hms.security.AuthorizationService;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.notification.service.NotificationTemplateRenderer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class EmailOutboxService {

    public static final int MAX_RETRY_ATTEMPTS = 3;

    private final EmailOutboxRepository outboxRepository;
    private final EmailDeliveryAttemptRepository attemptRepository;
    private final NotificationTemplateRepository templateRepository;
    private final AuthorizationService authorization;
    private final AuditService audit;

    public EmailOutboxService(EmailOutboxRepository outboxRepository,
                              EmailDeliveryAttemptRepository attemptRepository,
                              NotificationTemplateRepository templateRepository,
                              AuthorizationService authorization, AuditService audit) {
        this.outboxRepository = outboxRepository;
        this.attemptRepository = attemptRepository;
        this.templateRepository = templateRepository;
        this.authorization = authorization;
        this.audit = audit;
    }

    @Transactional
    public EmailOutbox queueEmail(String recipientEmail, String recipientName, String templateCode,
                                  Map<String, Object> templateVariables, UUID correlationId,
                                  String correlationType, UUID organizationId, UUID branchId,
                                  UUID actorId, Instant scheduledAt) {
        authorization.requireRole("SUPER_ADMIN");
        NotificationTemplate template = templateRepository.findActive(templateCode, "EMAIL", null)
                .orElseThrow(() -> new ResourceNotFoundException("EMAIL_TEMPLATE_NOT_FOUND",
                        "Email template not found: " + templateCode));
        var rendered = new NotificationTemplateRenderer().render(template, templateVariables);
        String subject = rendered.title();
        String body = rendered.body();
        EmailOutbox email = new EmailOutbox();
        email.setRecipientEmail(recipientEmail);
        email.setRecipientName(recipientName);
        email.setTemplateCode(templateCode);
        email.setSubject(subject);
        email.setBody(body);
        email.setStatus(EmailOutbox.STATUS_QUEUED);
        email.setScheduledAt(scheduledAt != null ? scheduledAt : Instant.now());
        email.setCorrelationId(correlationId);
        email.setCorrelationType(correlationType);
        email.setOrganizationId(organizationId);
        email.setBranchId(branchId);
        email.setActorId(actorId);
        EmailOutbox saved = outboxRepository.save(email);
        audit.record(AuditService.AuditEntry.of("EMAIL", "EMAIL_QUEUED", "EmailOutbox", saved.getId())
                .withOrganization(organizationId));
        return saved;
    }

    @Transactional
    public EmailOutbox markSent(UUID emailId, String providerMessageId, String providerResponse) {
        EmailOutbox email = outboxRepository.findByIdForUpdate(emailId)
                .orElseThrow(() -> new ResourceNotFoundException("EMAIL_NOT_FOUND", "Email not found: " + emailId));
        if (EmailOutbox.STATUS_SENT.equals(email.getStatus())) return email;
        email.setStatus(EmailOutbox.STATUS_SENT);
        email.setSentAt(Instant.now());
        recordAttempt(email, nextAttempt(emailId), providerMessageId, providerResponse, "SENT", null, null);
        return outboxRepository.save(email);
    }

    @Transactional
    public EmailOutbox markFailed(UUID emailId, Integer attemptNumber, String errorCode, String errorMessage) {
        EmailOutbox email = outboxRepository.findByIdForUpdate(emailId)
                .orElseThrow(() -> new ResourceNotFoundException("EMAIL_NOT_FOUND", "Email not found: " + emailId));
        if (EmailOutbox.STATUS_SENT.equals(email.getStatus())) return email;
        email.setStatus(EmailOutbox.STATUS_FAILED);
        recordAttempt(email, nextAttempt(emailId), null, null, "FAILED", errorCode, errorMessage);
        return outboxRepository.save(email);
    }

    public List<EmailOutbox> findDueEmails() {
        authorization.requireRole("SUPER_ADMIN");
        Instant now = Instant.now();
        return outboxRepository.findByStatusOrderByScheduledAtAsc(EmailOutbox.STATUS_QUEUED).stream()
                .filter(e -> e.getScheduledAt() != null && !e.getScheduledAt().isAfter(now))
                .toList();
    }

    public List<EmailOutbox> findByCorrelation(UUID correlationId, String correlationType) {
        authorization.requireRole("SUPER_ADMIN");
        return outboxRepository.findByCorrelationIdAndCorrelationType(correlationId, correlationType);
    }

    private void recordAttempt(EmailOutbox email, Integer attemptNumber, String providerMessageId,
                               String providerResponse, String status, String errorCode, String errorMessage) {
        EmailDeliveryAttempt attempt = new EmailDeliveryAttempt();
        attempt.setEmailOutboxId(email.getId());
        attempt.setAttemptNumber(attemptNumber);
        attempt.setProviderMessageId(providerMessageId);
        attempt.setProviderResponse(providerResponse);
        attempt.setStatus(status);
        attempt.setErrorCode(errorCode);
        attempt.setErrorMessage(errorMessage);
        attempt.setAttemptedAt(Instant.now());
        attemptRepository.save(attempt);
    }

    private int nextAttempt(UUID emailId) {
        return attemptRepository.findByEmailOutboxIdOrderByAttemptNumberAsc(emailId).stream()
                .mapToInt(attempt -> attempt.getAttemptNumber()).max().orElse(0) + 1;
    }
}
