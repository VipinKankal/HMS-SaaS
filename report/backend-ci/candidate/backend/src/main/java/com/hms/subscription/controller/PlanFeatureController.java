package com.hms.modules.subscription.controller;


import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.subscription.dto.response.PlanFeatureResponse;
import com.hms.modules.subscription.entity.PlanFeatureEntry;
import com.hms.modules.subscription.service.PlanFeatureService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "Subscriptions")
@RestController
@RequestMapping("/api/v1/plans/{planId}/features")
public class PlanFeatureController {

    private final PlanFeatureService service;

    public PlanFeatureController(PlanFeatureService service) {
        this.service = service;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Plan Feature", description = "list Plan Feature. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping
    public ResponseEntity<ApiResponse<List<PlanFeatureResponse>>> list(
            @PathVariable UUID planId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(planId), "Plan features retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "replace Plan Feature", description = "replace Plan Feature. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PutMapping
    public ResponseEntity<ApiResponse<List<PlanFeatureResponse>>> replace(
            @PathVariable UUID planId,
            @Valid @RequestBody List<PlanFeatureEntry> entries,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.replace(planId, entries), "Plan features replaced", requestId));
    }
}