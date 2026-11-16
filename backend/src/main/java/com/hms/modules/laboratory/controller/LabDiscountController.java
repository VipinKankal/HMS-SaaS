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

@RestController
@RequestMapping("/api/v1/laboratory/discounts")
public class LabDiscountController {

    private final LabDiscountService service;

    public LabDiscountController(LabDiscountService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<LabDiscountResponse>>> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String eligibleType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(service.list(status, eligibleType, page, size), "Laboratory discounts retrieved", null));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<LabDiscountResponse>> create(@Valid @RequestBody LabDiscountService.DiscountCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(service.create(request), "Laboratory discount draft created", null));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<LabDiscountResponse>> get(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(service.get(id), "Laboratory discount retrieved", null));
    }

    @PostMapping("/{id}/activate")
    public ResponseEntity<ApiResponse<LabDiscountResponse>> activate(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(service.activate(id), "Laboratory discount activation attempted", null));
    }
}
