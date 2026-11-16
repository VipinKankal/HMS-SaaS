package com.hms.modules.receptionist.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.receptionist.dto.request.AttendantPassCreateRequest;
import com.hms.modules.receptionist.dto.response.AttendantPassResponse;
import com.hms.modules.receptionist.service.AttendantPassService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;
@RestController
@RequestMapping("/api/v1/attendant-passes")
public class AttendantPassController {

    private final AttendantPassService service;

    public AttendantPassController(AttendantPassService service) {
        this.service = service;
    }
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<AttendantPassResponse>>> list(
            @RequestParam(required = false) UUID admissionId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(admissionId, page, size), "Attendant passes retrieved", requestId));
    }
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<AttendantPassResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Attendant pass retrieved", requestId));
    }
    @PostMapping
    public ResponseEntity<ApiResponse<AttendantPassResponse>> issue(
            @Valid @RequestBody AttendantPassCreateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.issue(request), "Attendant pass issued", requestId));
    }
    @PostMapping("/{id}/revoke")
    public ResponseEntity<ApiResponse<AttendantPassResponse>> revoke(
            @PathVariable UUID id,
            @RequestBody(required = false) String reason,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.revoke(id, reason), "Attendant pass revoked", requestId));
    }
}
