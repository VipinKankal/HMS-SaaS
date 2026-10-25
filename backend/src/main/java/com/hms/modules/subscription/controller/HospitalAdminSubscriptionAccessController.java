package com.hms.modules.subscription.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.subscription.dto.response.HospitalAdminSubscriptionAccessResponse;
import com.hms.modules.subscription.service.SubscriptionActivationRequestService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@io.swagger.v3.oas.annotations.tags.Tag(name = "Subscriptions")
@RestController
@RequestMapping("/api/v1/hospital-admin/subscription-access")
public class HospitalAdminSubscriptionAccessController {

    private final SubscriptionActivationRequestService service;

    public HospitalAdminSubscriptionAccessController(SubscriptionActivationRequestService service) {
        this.service = service;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "status Hospital Admin Subscription Access", description = "status Hospital Admin Subscription Access. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping
    public ResponseEntity<ApiResponse<HospitalAdminSubscriptionAccessResponse>> status(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.currentAdminAccess(),
                "Hospital Admin subscription access retrieved", requestId));
    }
}
