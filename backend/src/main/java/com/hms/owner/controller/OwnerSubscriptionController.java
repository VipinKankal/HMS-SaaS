package com.hms.owner.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.owner.dto.response.OwnerSubscriptionRenewResponse;
import com.hms.owner.service.OwnerSubscriptionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Hospital Owner subscription actions. Listing remains on OwnerDashboardController.
 */
@io.swagger.v3.oas.annotations.tags.Tag(name = "owner")
@RestController
@RequestMapping("/api/v1/owner/subscriptions")
public class OwnerSubscriptionController {

    private final OwnerSubscriptionService service;

    public OwnerSubscriptionController(OwnerSubscriptionService service) {
        this.service = service;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "renew Owner Subscription", description = "renew Owner Subscription. Service authorization checks include HOSPITAL_OWNER. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{subscriptionId}/renew")
    public ResponseEntity<ApiResponse<OwnerSubscriptionRenewResponse>> renew(
            @PathVariable UUID subscriptionId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.renew(subscriptionId), "Subscription renewed", requestId));
    }
}
