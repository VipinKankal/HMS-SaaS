package com.hms.modules.laboratory.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.modules.laboratory.dto.response.LabDiscountResponse;
import com.hms.modules.laboratory.service.LabDiscountService;
import java.util.UUID;

@io.swagger.v3.oas.annotations.tags.Tag(name = "pricing")
@RestController
@RequestMapping("/api/v1/laboratory/discounts")
public class LabDiscountController {

    private final LabDiscountService service;

    public LabDiscountController(LabDiscountService service) {
        this.service = service;
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "list Lab Discounts", description = "list Lab Discounts (draft configuration). Requires HOSPITAL_OWNER.")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<LabDiscountResponse>>> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String eligibleType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(service.list(status, eligibleType, page, size), "Laboratory discounts retrieved", null));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "create Lab Discount", description = "create a draft laboratory discount. Live billing remains BLOCKED until an approved discount policy exists. Requires HOSPITAL_OWNER.")
    @PostMapping
    public ResponseEntity<ApiResponse<LabDiscountResponse>> create(@Valid @RequestBody LabDiscountService.DiscountCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(service.create(request), "Laboratory discount draft created", null));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "get Lab Discount", description = "get a laboratory discount. Requires HOSPITAL_OWNER.")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<LabDiscountResponse>> get(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(service.get(id), "Laboratory discount retrieved", null));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "activate Lab Discount", description = "activation is BLOCKED pending approved discount policy. Requires HOSPITAL_OWNER.")
    @PostMapping("/{id}/activate")
    public ResponseEntity<ApiResponse<LabDiscountResponse>> activate(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(service.activate(id), "Laboratory discount activation attempted", null));
    }
}
