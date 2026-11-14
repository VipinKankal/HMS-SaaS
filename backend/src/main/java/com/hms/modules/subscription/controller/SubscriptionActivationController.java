package com.hms.modules.subscription.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.subscription.entity.Subscription;
import com.hms.modules.subscription.entity.SubscriptionActivation;
import com.hms.modules.subscription.repository.SubscriptionRepository;
import com.hms.modules.subscription.repository.SubscriptionActivationRepository;
import com.hms.security.AuthorizationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/subscriptions")
public class SubscriptionActivationController {

    private final SubscriptionRepository subscriptions;
    private final SubscriptionActivationRepository activations;
    private final AuthorizationService authorization;

    public SubscriptionActivationController(SubscriptionRepository subscriptions,
                                            SubscriptionActivationRepository activations,
                                            AuthorizationService authorization) {
        this.subscriptions = subscriptions;
        this.activations = activations;
        this.authorization = authorization;
    }

    @PostMapping("/{subscriptionId}/activate")
    @Transactional
    public ResponseEntity<ApiResponse<SubscriptionActivation>> activate(
            @PathVariable UUID subscriptionId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authorization.requireAnyRole("SUPER_ADMIN", "HOSPITAL_ADMIN");
        if (activations.existsBySubscriptionId(subscriptionId)) {
            var existing = activations.findBySubscriptionId(subscriptionId)
                    .orElseThrow(() -> new IllegalStateException("Activation record inconsistent"));
            return ResponseEntity.ok(ApiResponse.success(existing, "Subscription already activated", requestId));
        }
        var subscription = subscriptions.findById(subscriptionId)
                .orElseThrow(() -> new IllegalArgumentException("Subscription not found: " + subscriptionId));
        SubscriptionActivation activation = new SubscriptionActivation();
        activation.setSubscriptionId(subscriptionId);
        activation.setOrganizationId(subscription.getOrganizationId());
        activation.setBranchId(subscription.getBranchId());
        activation.setActivatedByUserId(authorization.currentUserId());
        activation.setActivatedAt(Instant.now());
        activation.setFirstLoginAt(Instant.now());
        var saved = activations.save(activation);
        return ResponseEntity.ok(ApiResponse.success(saved, "Subscription activated", requestId));
    }

    @GetMapping("/{subscriptionId}/activation")
    public ResponseEntity<ApiResponse<SubscriptionActivation>> getActivation(
            @PathVariable UUID subscriptionId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authorization.requireRole("SUPER_ADMIN");
        var activation = activations.findBySubscriptionId(subscriptionId)
                .orElseThrow(() -> new IllegalArgumentException("Subscription activation not found: " + subscriptionId));
        return ResponseEntity.ok(ApiResponse.success(activation, "Subscription activation retrieved", requestId));
    }
}
