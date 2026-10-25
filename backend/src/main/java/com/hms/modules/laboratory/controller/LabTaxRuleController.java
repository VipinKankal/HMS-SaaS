package com.hms.modules.laboratory.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.modules.laboratory.dto.response.LabTaxRuleResponse;
import com.hms.modules.laboratory.service.LabTaxRuleService;
import java.util.UUID;

@io.swagger.v3.oas.annotations.tags.Tag(name = "pricing")
@RestController
@RequestMapping("/api/v1/laboratory/tax-rules")
public class LabTaxRuleController {

    private final LabTaxRuleService service;

    public LabTaxRuleController(LabTaxRuleService service) {
        this.service = service;
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "list Lab Tax Rules", description = "list Lab Tax Rules (safe configuration). Requires HOSPITAL_OWNER.")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<LabTaxRuleResponse>>> list(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(service.list(status, page, size), "Laboratory tax rules retrieved", null));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "create Lab Tax Rule", description = "create a draft laboratory tax rule. Live billing remains BLOCKED until verified tax treatment exists. Requires HOSPITAL_OWNER.")
    @PostMapping
    public ResponseEntity<ApiResponse<LabTaxRuleResponse>> create(@Valid @RequestBody LabTaxRuleService.TaxRuleCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(service.create(request), "Laboratory tax rule draft created", null));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "get Lab Tax Rule", description = "get a laboratory tax rule. Requires HOSPITAL_OWNER.")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<LabTaxRuleResponse>> get(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(service.get(id), "Laboratory tax rule retrieved", null));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "publish Lab Tax Rule", description = "publication is BLOCKED pending verified laboratory tax treatment. Requires HOSPITAL_OWNER.")
    @PostMapping("/{id}/publish")
    public ResponseEntity<ApiResponse<LabTaxRuleResponse>> publish(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(service.publish(id), "Laboratory tax rule publication attempted", null));
    }
}
