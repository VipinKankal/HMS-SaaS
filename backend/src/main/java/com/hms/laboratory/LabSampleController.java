package com.hms.laboratory;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/lab-samples")
public class LabSampleController {

    private final LabSampleService service;

    public LabSampleController(LabSampleService service) {
        this.service = service;
    }

    @GetMapping("/order/{labOrderId}")
    public ResponseEntity<ApiResponse<List<LabSampleResponse>>> listByOrder(
            @PathVariable UUID labOrderId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listByOrder(labOrderId), "Lab samples retrieved", requestId));
    }

    @PostMapping("/order/{labOrderId}")
    public ResponseEntity<ApiResponse<LabSampleResponse>> collect(
            @PathVariable UUID labOrderId,
            @Valid @RequestBody LabSampleRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.collect(labOrderId, request), "Lab sample collected", requestId));
    }

    @PutMapping("/{id}/receive")
    public ResponseEntity<ApiResponse<LabSampleResponse>> receive(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.receive(id), "Lab sample received", requestId));
    }

    @PutMapping("/{id}/reject")
    public ResponseEntity<ApiResponse<LabSampleResponse>> reject(
            @PathVariable UUID id,
            @Valid @RequestBody LabSampleRejectRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.reject(id, request.reason()), "Lab sample rejected", requestId));
    }
}