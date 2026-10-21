package com.hms.modules.opd.queue;



import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.opd.dto.response.OpdVisitResponse;
@io.swagger.v3.oas.annotations.tags.Tag(name = "Outpatient Care")
@RestController
@RequestMapping("/api/v1/opd/queue")
public class OpdQueueController {

    private final OpdQueueService service;

    public OpdQueueController(OpdQueueService service) {
        this.service = service;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "get Queue Opd Queue", description = "get Queue Opd Queue. Service authorization checks include OPD_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<OpdVisitResponse>>> getQueue(
            @RequestParam UUID branchId,
            @RequestParam(required = false) List<String> status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.getQueue(branchId, status, page, size), "OPD queue retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "call Opd Queue", description = "call Opd Queue. Service authorization checks include COMPLETED. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{visitId}/call")
    public ResponseEntity<ApiResponse<OpdVisitResponse>> call(
            @PathVariable UUID visitId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.call(visitId), "Patient called", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "start Opd Queue", description = "start Opd Queue. Service authorization checks include COMPLETED. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{visitId}/start")
    public ResponseEntity<ApiResponse<OpdVisitResponse>> start(
            @PathVariable UUID visitId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.start(visitId), "Consultation started", requestId));
    }
}