package com.hms.receptionist.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.receptionist.dto.request.ShiftHandoverCreateRequest;
import com.hms.receptionist.dto.response.ShiftHandoverResponse;
import com.hms.receptionist.service.ShiftHandoverService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Tag(name = "11 Receptionist - Shift Handover")
@RestController
@RequestMapping("/api/v1/shift-handovers")
public class ShiftHandoverController {

    private final ShiftHandoverService service;

    public ShiftHandoverController(ShiftHandoverService service) {
        this.service = service;
    }

    @Operation(summary = "List shift handovers for date")
    @GetMapping
    public ResponseEntity<ApiResponse<List<ShiftHandoverResponse>>> list(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listForDate(date), "Handovers retrieved", requestId));
    }

    @Operation(summary = "Get shift handover")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ShiftHandoverResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Handover retrieved", requestId));
    }

    @Operation(summary = "Create shift handover")
    @PostMapping
    public ResponseEntity<ApiResponse<ShiftHandoverResponse>> create(
            @Valid @RequestBody ShiftHandoverCreateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Handover created", requestId));
    }

    @Operation(summary = "Submit shift handover")
    @PostMapping("/{id}/submit")
    public ResponseEntity<ApiResponse<ShiftHandoverResponse>> submit(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.submit(id), "Handover submitted", requestId));
    }

    @Operation(summary = "Acknowledge shift handover")
    @PostMapping("/{id}/acknowledge")
    public ResponseEntity<ApiResponse<ShiftHandoverResponse>> acknowledge(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.acknowledge(id), "Handover acknowledged", requestId));
    }
}
