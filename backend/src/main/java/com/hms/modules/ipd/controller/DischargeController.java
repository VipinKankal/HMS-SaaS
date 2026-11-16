package com.hms.modules.ipd.controller;


import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.ipd.dto.response.DischargeResponse;
import com.hms.modules.ipd.service.DischargeService;
@RestController
@RequestMapping("/api/v1/discharges")
public class DischargeController {

    private final DischargeService service;

    public DischargeController(DischargeService service) {
        this.service = service;
    }
    @PostMapping("/{dischargeId}/finalize")
    public ResponseEntity<ApiResponse<DischargeResponse>> finalize(
            @PathVariable UUID dischargeId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.finalize(dischargeId), "Discharge finalized", requestId));
    }
}
