package com.hms.modules.organization.controller;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.organization.dto.request.HospitalSettingRequest;
import com.hms.modules.organization.dto.response.HospitalSettingResponse;
import com.hms.modules.organization.service.HospitalSettingService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "Organizations")
@RestController
@RequestMapping("/api/v1/organizations/{organizationId}/settings")
public class HospitalSettingController {

    private final HospitalSettingService service;

    public HospitalSettingController(HospitalSettingService service) {
        this.service = service;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "get Hospital Setting", description = "get Hospital Setting. Service authorization checks include ORGANIZATION_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping
    public ResponseEntity<ApiResponse<HospitalSettingResponse>> get(
            @PathVariable UUID organizationId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(organizationId), "Hospital settings retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "update Hospital Setting", description = "update Hospital Setting. Service authorization checks include ORGANIZATION_UPDATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PutMapping
    public ResponseEntity<ApiResponse<HospitalSettingResponse>> update(
            @PathVariable UUID organizationId,
            @Valid @RequestBody HospitalSettingRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(organizationId, request), "Hospital settings updated", requestId));
    }
}
