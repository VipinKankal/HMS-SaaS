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
@RestController
@RequestMapping("/api/v1/opd/queue")
public class OpdQueueController {

    private final OpdQueueService service;

    public OpdQueueController(OpdQueueService service) {
        this.service = service;
    }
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
    @PostMapping("/{visitId}/call")
    public ResponseEntity<ApiResponse<OpdVisitResponse>> call(
            @PathVariable UUID visitId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.call(visitId), "Patient called", requestId));
    }
    @PostMapping("/{visitId}/start")
    public ResponseEntity<ApiResponse<OpdVisitResponse>> start(
            @PathVariable UUID visitId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.start(visitId), "Consultation started", requestId));
    }
}
