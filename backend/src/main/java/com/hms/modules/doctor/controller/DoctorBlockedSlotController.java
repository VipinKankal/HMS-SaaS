package com.hms.modules.doctor.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.doctor.dto.request.DoctorBlockedSlotRequest;
import com.hms.modules.doctor.dto.response.DoctorBlockedSlotResponse;
import com.hms.modules.doctor.service.DoctorBlockedSlotService;
@RestController
@RequestMapping("/api/v1/doctors/{doctorId}/blocked-slots")
public class DoctorBlockedSlotController {

    private final DoctorBlockedSlotService service;

    public DoctorBlockedSlotController(DoctorBlockedSlotService service) {
        this.service = service;
    }
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<DoctorBlockedSlotResponse>>> list(
            @PathVariable UUID doctorId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listByDoctor(doctorId, page, size), "Blocked slots retrieved", requestId));
    }
    @PostMapping
    public ResponseEntity<ApiResponse<DoctorBlockedSlotResponse>> create(
            @PathVariable UUID doctorId,
            @Valid @RequestBody DoctorBlockedSlotRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(doctorId, request), "Blocked slot created", requestId));
    }
    @DeleteMapping("/{slotId}")
    public ResponseEntity<Void> delete(
            @PathVariable UUID doctorId,
            @PathVariable UUID slotId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        service.delete(doctorId, slotId);
        return ResponseEntity.noContent().build();
    }
}
