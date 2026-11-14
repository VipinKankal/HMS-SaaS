package com.hms.modules.email.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.notification.repository.NotificationRepository;
import com.hms.security.AuthorizationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/super-admin/hospitals/{hospitalId}/email-status")
public class HospitalEmailStatusController {
    private final NotificationRepository notifications;
    private final AuthorizationService authorization;

    public HospitalEmailStatusController(NotificationRepository notifications, AuthorizationService authorization) {
        this.notifications = notifications;
        this.authorization = authorization;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<HospitalEmailStatus>> getStatus(
            @PathVariable UUID hospitalId,
            @RequestParam String templateCode,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authorization.requireRole("SUPER_ADMIN");
        var status = notifications.findFirstByOrganizationIdAndChannelAndEventTypeOrderByCreatedAtDesc(
                hospitalId, "EMAIL", templateCode)
                .map(item -> new HospitalEmailStatus(item.getId(), item.getStatus(), item.getScheduledAt(),
                        item.getSentAt(), item.getAttemptCount(), item.getLastError()))
                .orElse(new HospitalEmailStatus(null, "NOT_QUEUED", null, null, 0, null));
        return ResponseEntity.ok(ApiResponse.success(status, "Email status retrieved", requestId));
    }

    public record HospitalEmailStatus(UUID id, String status, java.time.Instant scheduledAt,
                                      java.time.Instant sentAt, Integer attemptCount, String lastError) { }
}
