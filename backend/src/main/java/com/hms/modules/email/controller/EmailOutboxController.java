package com.hms.modules.email.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.email.dto.EmailOutboxResponse;
import com.hms.modules.email.dto.EmailListResponse;
import com.hms.modules.email.service.EmailOutboxService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/super-admin/emails")
public class EmailOutboxController {

    private final EmailOutboxService service;

    public EmailOutboxController(EmailOutboxService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<EmailListResponse>> listEmails(
            @RequestParam(required = false) UUID correlationId,
            @RequestParam(required = false) String correlationType,
            @RequestParam(required = false) String status,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        List<EmailOutboxResponse> emails;
        if (correlationId != null && correlationType != null) {
            emails = service.findByCorrelation(correlationId, correlationType).stream()
                    .map(this::toResponse).collect(Collectors.toList());
        } else {
            emails = service.findDueEmails().stream()
                    .map(this::toResponse).collect(Collectors.toList());
        }
        return ResponseEntity.ok(ApiResponse.success(
                new EmailListResponse(emails, emails.size()), "Emails retrieved", requestId));
    }

    private EmailOutboxResponse toResponse(com.hms.modules.email.entity.EmailOutbox email) {
        return new EmailOutboxResponse(email.getId(), email.getRecipientEmail(), email.getRecipientName(),
                email.getTemplateCode(), email.getSubject(), email.getStatus(),
                email.getScheduledAt(), email.getSentAt(), email.getCorrelationId(),
                email.getCorrelationType(), email.getOrganizationId(), email.getBranchId(),
                email.getActorId(), email.getCreatedAt());
    }
}
