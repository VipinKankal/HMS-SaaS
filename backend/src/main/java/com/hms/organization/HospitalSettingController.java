package com.hms.organization;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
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

@RestController
@RequestMapping("/api/v1/organizations/{organizationId}/settings")
public class HospitalSettingController {

    private final HospitalSettingService service;

    public HospitalSettingController(HospitalSettingService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<HospitalSettingResponse>> get(
            @PathVariable UUID organizationId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(organizationId), "Hospital settings retrieved", requestId));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<HospitalSettingResponse>> update(
            @PathVariable UUID organizationId,
            @Valid @RequestBody HospitalSettingRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(organizationId, request), "Hospital settings updated", requestId));
    }
}
