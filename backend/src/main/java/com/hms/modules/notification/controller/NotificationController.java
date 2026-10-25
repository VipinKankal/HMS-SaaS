package com.hms.modules.notification.controller;


import com.hms.modules.notification.service.NotificationDeliveryService.DeliveryOutcome;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;
import java.time.Instant;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.notification.dto.request.NotificationRequest;
import com.hms.modules.notification.dto.request.NotificationTemplateRequest;
import com.hms.modules.notification.dto.response.NotificationLogResponse;
import com.hms.modules.notification.dto.response.NotificationResponse;
import com.hms.modules.notification.dto.response.NotificationTemplateResponse;
import com.hms.modules.notification.service.NotificationService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "Notifications")
@RestController
@RequestMapping("/api/v1")
public class NotificationController {

    private final NotificationService service;

    public NotificationController(NotificationService service) {
        this.service = service;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "create Notification", description = "create Notification. Service authorization checks include NOTIFICATION_SEND. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping("/notifications")
    public ResponseEntity<ApiResponse<NotificationResponse>> create(
            @Valid @RequestBody NotificationRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Notification created", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Notification", description = "list Notification. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/notifications")
    public ResponseEntity<ApiResponse<PageResponse<NotificationResponse>>> list(
            @RequestParam(required = false) UUID userId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(userId, status, unreadOnly, page, size), "Notifications retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "unread Count Notification", description = "unread Count Notification. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/notifications/unread-count")
    public ResponseEntity<ApiResponse<Map<String, Long>>> unreadCount(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(Map.of("count", service.unreadCount()), "Unread notification count retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "get Notification", description = "get Notification. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/notifications/{id}")
    public ResponseEntity<ApiResponse<NotificationResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Notification retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "mark Read Notification", description = "mark Read Notification. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/notifications/{id}/read")
    public ResponseEntity<ApiResponse<NotificationResponse>> markRead(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.markRead(id), "Notification marked as read", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "mark All Read Notification", description = "mark All Read Notification. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/notifications/read-all")
    public ResponseEntity<ApiResponse<Map<String, Integer>>> markAllRead(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        int updated = service.markAllRead();
        return ResponseEntity.ok(ApiResponse.success(
                Map.of("updated", updated), "Notifications marked as read", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "clear All Notification", description = "clear All Notification. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/notifications/clear-all")
    public ResponseEntity<ApiResponse<Map<String, Instant>>> clearAll(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                Map.of("clearedBefore", service.clearAll()), "Notifications cleared", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "clear One Notification", description = "clear One Notification. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/notifications/{id}/clear")
    public ResponseEntity<ApiResponse<Void>> clearOne(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        service.clearOne(id);
        return ResponseEntity.ok(ApiResponse.success(null, "Notification cleared", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Templates Notification", description = "list Templates Notification. Service authorization checks include NOTIFICATION_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/notification-templates")
    public ResponseEntity<ApiResponse<PageResponse<NotificationTemplateResponse>>> listTemplates(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listTemplates(page, size), "Notification templates retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "create Template Notification", description = "create Template Notification. Service authorization checks include NOTIFICATION_SEND. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping("/notification-templates")
    public ResponseEntity<ApiResponse<NotificationTemplateResponse>> createTemplate(
            @RequestBody NotificationTemplateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.createTemplate(request), "Notification template created", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "update Template Notification", description = "update Template Notification. Service authorization checks include NOTIFICATION_SEND. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PutMapping("/notification-templates/{templateId}")
    public ResponseEntity<ApiResponse<NotificationTemplateResponse>> updateTemplate(
            @PathVariable UUID templateId,
            @RequestBody NotificationTemplateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.updateTemplate(templateId, request), "Notification template updated", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "cancel Notification", description = "cancel Notification. Service authorization checks include NOTIFICATION_SEND. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PatchMapping("/notifications/{id}/cancel")
    public ResponseEntity<ApiResponse<NotificationResponse>> cancel(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.cancel(id), "Notification cancelled", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "dispatch Notification", description = "dispatch Notification. Service authorization checks include NOTIFICATION_SEND. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/notifications/{id}/dispatch")
    public ResponseEntity<ApiResponse<DeliveryOutcome>> dispatch(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.accepted().body(ApiResponse.success(
                service.dispatch(id), "Notification dispatch attempted", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Logs Notification", description = "list Logs Notification. Service authorization checks include NOTIFICATION_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/notification-logs")
    public ResponseEntity<ApiResponse<PageResponse<NotificationLogResponse>>> listLogs(
            @RequestParam(required = false) UUID notificationId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listLogs(notificationId, page, size), "Notification logs retrieved", requestId));
    }
}
