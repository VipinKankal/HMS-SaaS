package com.hms.receptionist.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.receptionist.dto.request.AttendantPassCreateRequest;
import com.hms.receptionist.dto.response.AttendantPassResponse;
import com.hms.receptionist.service.AttendantPassService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;
@io.swagger.v3.oas.annotations.tags.Tag(name = "receptionist")
@RestController
@RequestMapping("/api/v1/attendant-passes")
public class AttendantPassController {

    private final AttendantPassService service;

    public AttendantPassController(AttendantPassService service) {
        this.service = service;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Attendant Pass", description = "list Attendant Pass. Service authorization checks include RECEP_ADMISSION_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<AttendantPassResponse>>> list(
            @RequestParam(required = false) UUID admissionId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(admissionId, page, size), "Attendant passes retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "get Attendant Pass", description = "get Attendant Pass. Service authorization checks include RECEP_ADMISSION_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<AttendantPassResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Attendant pass retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "issue Attendant Pass", description = "issue Attendant Pass. Service authorization checks include RECEP_ADMISSION_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping
    public ResponseEntity<ApiResponse<AttendantPassResponse>> issue(
            @Valid @RequestBody AttendantPassCreateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.issue(request), "Attendant pass issued", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "revoke Attendant Pass", description = "revoke Attendant Pass. Service authorization checks include RECEP_ADMISSION_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{id}/revoke")
    public ResponseEntity<ApiResponse<AttendantPassResponse>> revoke(
            @PathVariable UUID id,
            @RequestBody(required = false) String reason,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.revoke(id, reason), "Attendant pass revoked", requestId));
    }
}
