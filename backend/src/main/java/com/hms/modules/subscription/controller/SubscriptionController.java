package com.hms.modules.subscription.controller;


import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.subscription.dto.request.SubscriptionRequest;
import com.hms.modules.subscription.dto.request.SubscriptionStatusRequest;
import com.hms.modules.subscription.dto.request.SubscriptionPlanChangeRequest;
import com.hms.modules.subscription.dto.request.SubscriptionAddOnRequest;
import com.hms.modules.subscription.dto.response.SubscriptionAddOnResponse;
import com.hms.modules.subscription.dto.response.SubscriptionResponse;
import com.hms.modules.subscription.service.SubscriptionService;
@RestController
@RequestMapping("/api/v1/subscriptions")
public class SubscriptionController {

    private final SubscriptionService service;

    public SubscriptionController(SubscriptionService service) {
        this.service = service;
    }
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<SubscriptionResponse>>> list(
            @RequestParam(name = "organizationId", required = false) UUID organizationId,
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(status, page, size),
                "Subscriptions retrieved", requestId));
    }
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<SubscriptionResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Subscription retrieved", requestId));
    }
    @PostMapping
    public ResponseEntity<ApiResponse<SubscriptionResponse>> create(
            @Valid @RequestBody SubscriptionRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Subscription created", requestId));
    }
    @PostMapping("/{id}/status")
    public ResponseEntity<ApiResponse<SubscriptionResponse>> changeStatus(
            @PathVariable UUID id,
            @Valid @RequestBody SubscriptionStatusRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.transitionStatus(id, request.status()), "Subscription status updated", requestId));
    }
    @PostMapping("/{id}/plan")
    public ResponseEntity<ApiResponse<SubscriptionResponse>> changePlan(
            @PathVariable UUID id, @Valid @RequestBody SubscriptionPlanChangeRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.changePlan(id, request), "Subscription plan changed", requestId));
    }
    @GetMapping("/{id}/add-ons")
    public ResponseEntity<ApiResponse<java.util.List<SubscriptionAddOnResponse>>> listAddOns(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.listAddOns(id), "Subscription add-ons retrieved", requestId));
    }
    @PostMapping("/{id}/add-ons")
    public ResponseEntity<ApiResponse<SubscriptionAddOnResponse>> assignAddOn(
            @PathVariable UUID id, @Valid @RequestBody SubscriptionAddOnRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.assignAddOn(id, request), "Subscription add-on assigned", requestId));
    }
    @PostMapping("/{id}/activate")
    public ResponseEntity<ApiResponse<SubscriptionResponse>> activate(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.transitionStatus(id, "ACTIVE"), "Subscription activated", requestId));
    }
    @PostMapping("/{id}/pause")
    public ResponseEntity<ApiResponse<SubscriptionResponse>> pause(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.transitionStatus(id, "PAUSED"), "Subscription paused", requestId));
    }
    @PostMapping("/{id}/resume")
    public ResponseEntity<ApiResponse<SubscriptionResponse>> resume(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.transitionStatus(id, "ACTIVE"), "Subscription resumed", requestId));
    }
    @PostMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<SubscriptionResponse>> cancel(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.transitionStatus(id, "CANCELLED"), "Subscription cancelled", requestId));
    }
}
