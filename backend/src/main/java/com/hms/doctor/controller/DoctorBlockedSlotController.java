package com.hms.doctor.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.doctor.dto.request.DoctorBlockedSlotRequest;
import com.hms.doctor.dto.response.DoctorBlockedSlotResponse;
import com.hms.doctor.service.DoctorBlockedSlotService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "02 Doctor - Profile & Settings")
@RestController
@RequestMapping("/api/v1/doctors/{doctorId}/blocked-slots")
public class DoctorBlockedSlotController {

    private final DoctorBlockedSlotService service;

    public DoctorBlockedSlotController(DoctorBlockedSlotService service) {
        this.service = service;
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "list Doctor Blocked Slot", description = "list Doctor Blocked Slot. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "02 Doctor - Profile & Settings")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<DoctorBlockedSlotResponse>>> list(
            @PathVariable UUID doctorId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listByDoctor(doctorId, page, size), "Blocked slots retrieved", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "create Doctor Blocked Slot", description = "create Doctor Blocked Slot. Service authorization checks include DOCTOR_UPDATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "02 Doctor - Profile & Settings")
    @PostMapping
    public ResponseEntity<ApiResponse<DoctorBlockedSlotResponse>> create(
            @PathVariable UUID doctorId,
            @Valid @RequestBody DoctorBlockedSlotRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(doctorId, request), "Blocked slot created", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "delete Doctor Blocked Slot", description = "delete Doctor Blocked Slot. Service authorization checks include DOCTOR_UPDATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "Completed without a response body")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "02 Doctor - Profile & Settings")
    @DeleteMapping("/{slotId}")
    public ResponseEntity<Void> delete(
            @PathVariable UUID doctorId,
            @PathVariable UUID slotId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        service.delete(doctorId, slotId);
        return ResponseEntity.noContent().build();
    }
}
