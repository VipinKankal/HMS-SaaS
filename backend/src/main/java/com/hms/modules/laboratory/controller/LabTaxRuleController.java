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

@RestController
@RequestMapping("/api/v1/laboratory/tax-rules")
public class LabTaxRuleController {

    private final LabTaxRuleService service;

    public LabTaxRuleController(LabTaxRuleService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<LabTaxRuleResponse>>> list(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(service.list(status, page, size), "Laboratory tax rules retrieved", null));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<LabTaxRuleResponse>> create(@Valid @RequestBody LabTaxRuleService.TaxRuleCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(service.create(request), "Laboratory tax rule draft created", null));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<LabTaxRuleResponse>> get(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(service.get(id), "Laboratory tax rule retrieved", null));
    }

    @PostMapping("/{id}/publish")
    public ResponseEntity<ApiResponse<LabTaxRuleResponse>> publish(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(service.publish(id), "Laboratory tax rule publication attempted", null));
    }
}
