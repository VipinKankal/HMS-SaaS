package com.hms.modules.opd.controller;

import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.opd.dto.request.OpdVisitRequest;
import com.hms.modules.opd.dto.request.OpdVisitStatusRequest;
import com.hms.modules.opd.dto.response.OpdVisitResponse;
import com.hms.modules.opd.service.OpdVisitService;
@RestController
@RequestMapping("/api/v1")
public class OpdVisitController {

    private final OpdVisitService service;

    public OpdVisitController(OpdVisitService service) {
        this.service = service;
    }
    @GetMapping("/opd-visits")
    public ResponseEntity<ApiResponse<PageResponse<OpdVisitResponse>>> list(
            @RequestParam(required = false) UUID patientId,
            @RequestParam(required = false) UUID doctorId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate visitDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        Instant visitDateStart = visitDate != null ? visitDate.atStartOfDay().toInstant(ZoneOffset.UTC) : null;
        return ResponseEntity.ok(ApiResponse.success(
                service.list(patientId, doctorId, status, visitDateStart, from, to, page, size),
                "OPD visits retrieved", requestId));
    }
    @GetMapping("/opd/visits")
    public ResponseEntity<ApiResponse<PageResponse<OpdVisitResponse>>> listLegacy(
            @RequestParam(required = false) UUID patientId,
            @RequestParam(required = false) UUID doctorId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(patientId, doctorId, status, null, null, null, page, size),
                "OPD visits retrieved", requestId));
    }
    @GetMapping({"/opd-visits/{id}", "/opd/visits/{id}"})
    public ResponseEntity<ApiResponse<OpdVisitResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "OPD visit retrieved", requestId));
    }
    @PostMapping({"/opd-visits", "/opd/visits"})
    public ResponseEntity<ApiResponse<OpdVisitResponse>> create(
            @Valid @RequestBody OpdVisitRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "OPD visit created", requestId));
    }
    @PutMapping({"/opd-visits/{id}", "/opd/visits/{id}"})
    public ResponseEntity<ApiResponse<OpdVisitResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody OpdVisitRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(id, request), "OPD visit updated", requestId));
    }
    @PostMapping({"/opd-visits/{id}/status"})
    public ResponseEntity<ApiResponse<OpdVisitResponse>> updateStatus(
            @PathVariable UUID id,
            @Valid @RequestBody OpdVisitStatusRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.updateStatus(id, request.status()), "OPD visit status updated", requestId));
    }
    @PostMapping({"/opd/visits/{id}/check-in"})
    public ResponseEntity<ApiResponse<OpdVisitResponse>> checkIn(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.updateStatus(id, "WAITING"), "OPD visit checked in", requestId));
    }
    @PostMapping({"/opd/visits/{id}/complete"})
    public ResponseEntity<ApiResponse<OpdVisitResponse>> complete(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.updateStatus(id, "COMPLETED"), "OPD visit completed", requestId));
    }
}
