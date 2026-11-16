package com.hms.modules.notification.controller;

import com.hms.common.exception.BusinessRuleException;
import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.notification.entity.Notification;
import com.hms.modules.notification.repository.NotificationRepository;
import com.hms.modules.notification.service.NotificationDeliveryStore;
import com.hms.modules.invitation.service.HospitalOwnerInvitationService;
import com.hms.security.AuthorizationService;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/v1/super-admin/failed-emails")
public class FailedEmailController {
    private static final Pattern INVITATION_MARKER = Pattern.compile(
            "__HMS_INVITATION_URL_([0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12})__");
    private final NotificationRepository repository;
    private final NotificationDeliveryStore deliveryStore;
    private final HospitalOwnerInvitationService invitationService;
    private final AuthorizationService authorization;

    public FailedEmailController(NotificationRepository repository, NotificationDeliveryStore deliveryStore,
                                 HospitalOwnerInvitationService invitationService,
                                 AuthorizationService authorization) {
        this.repository = repository;
        this.deliveryStore = deliveryStore;
        this.invitationService = invitationService;
        this.authorization = authorization;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<FailedEmail>>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authorization.requireRole("SUPER_ADMIN");
        if (page < 0 || size < 1 || size > 100) {
            throw new BusinessRuleException("INVALID_PAGE", "Page must be nonnegative and size must be 1 to 100");
        }
        List<FailedEmail> emails = repository.findByChannelAndStatusOrderByCreatedAtDesc(
                "EMAIL", "FAILED", PageRequest.of(page, size)).stream().map(FailedEmail::from).toList();
        return ResponseEntity.ok(ApiResponse.success(emails, "Failed emails retrieved", requestId));
    }

    @PostMapping("/{id}/retry")
    public ResponseEntity<ApiResponse<UUID>> retry(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authorization.requireRole("SUPER_ADMIN");
        Notification notification = repository.findById(id).orElse(null);
        if (notification == null || !"EMAIL".equals(notification.getChannel())
                || !"FAILED".equals(notification.getStatus())) {
            throw new BusinessRuleException("EMAIL_NOT_FAILED", "Only a failed email can be requeued");
        }
        String body = notification.getBody();
        if (body != null && body.contains("__HMS_INVITATION_URL_")) {
            Matcher marker = INVITATION_MARKER.matcher(body);
            if (!marker.find() || body.replace(marker.group(), "").contains("__HMS_INVITATION_URL_")) {
                throw new BusinessRuleException("INVITATION_MARKER_INVALID", "Invitation email has an invalid link marker");
            }
            // The delivery path repeats this check, so a revoked or expired invite cannot be sent later.
            invitationService.transientInviteUrl(UUID.fromString(marker.group(1)));
        }
        if (!deliveryStore.requeueFailedEmail(id)) {
            throw new BusinessRuleException("EMAIL_NOT_FAILED", "Only a failed email can be requeued");
        }
        return ResponseEntity.ok(ApiResponse.success(id, "Email queued for retry", requestId));
    }

    public record FailedEmail(UUID id, UUID organizationId, UUID branchId, String recipient,
                              String eventType, int attempts, Instant createdAt, Instant updatedAt) {
        static FailedEmail from(Notification n) {
            return new FailedEmail(n.getId(), n.getOrganizationId(), n.getBranchId(), n.getRecipient(),
                    n.getEventType(), n.getAttemptCount(), n.getCreatedAt(), n.getUpdatedAt());
        }
    }
}
