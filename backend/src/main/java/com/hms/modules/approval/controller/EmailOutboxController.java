package com.hms.modules.approval.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.notification.entity.NotificationEvent;
import com.hms.modules.notification.repository.NotificationEventRepository;
import com.hms.security.AuthorizationService;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController("notificationEventEmailOutboxController")
@RequestMapping("/api/v1/super-admin/notification-events")
public class EmailOutboxController {

    private final NotificationEventRepository notificationEventRepository;
    private final AuthorizationService authorization;

    public EmailOutboxController(NotificationEventRepository notificationEventRepository,
                                 AuthorizationService authorization) {
        this.notificationEventRepository = notificationEventRepository;
        this.authorization = authorization;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<EmailResponse>>> listEmails(
            @RequestParam(required = false) UUID organizationId,
            @RequestParam(required = false) UUID branchId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authorization.requireRole("SUPER_ADMIN");
        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        List<NotificationEvent> events;
        if (organizationId != null) {
            events = notificationEventRepository.findByOrganizationId(organizationId, pageable);
        } else if (branchId != null) {
            events = notificationEventRepository.findByBranchId(branchId, pageable);
        } else if ("PENDING".equalsIgnoreCase(status)) {
            events = notificationEventRepository.findByActionRequiredTrueOrderByCreatedAtDesc(pageable);
        } else {
            events = notificationEventRepository.findAll(pageable).stream().toList();
        }
        List<EmailResponse> responses = events.stream().map(e -> new EmailResponse(
                e.getId(), e.getOrganizationId(), e.getBranchId(), e.getActorId(), e.getActorRole(),
                e.getNotificationType(), e.getTemplateCode(), e.getRecipientEmail(), e.getRecipientName(),
                e.getStatus(), e.isActionRequired(), e.getCompletedAt(), e.getCorrelationId(),
                e.getMetadata(), e.getCreatedAt(), e.getUpdatedAt()
        )).collect(Collectors.toList());
        return ResponseEntity.ok(ApiResponse.success(responses, "Emails retrieved", requestId));
    }

    public record EmailResponse(
            UUID id, UUID organizationId, UUID branchId, UUID actorId, String actorRole,
            String notificationType, String templateCode, String recipientEmail, String recipientName,
            String status, boolean actionRequired, java.time.Instant completedAt,
            UUID correlationId, Object metadata, java.time.Instant createdAt, java.time.Instant updatedAt
    ) { }
}
