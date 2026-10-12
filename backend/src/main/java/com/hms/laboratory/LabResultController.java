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
@RequestMapping("/api/v1/lab-results")
public class LabResultController {

    private final LabResultService service;

    public LabResultController(LabResultService service) {
        this.service = service;
    }

    @GetMapping("/order-item/{labOrderItemId}")
    public ResponseEntity<ApiResponse<LabResultResponse>> getByOrderItem(
            @PathVariable UUID labOrderItemId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.getByOrderItem(labOrderItemId), "Lab result retrieved", requestId));
    }

    @GetMapping("/order/{labOrderId}")
    public ResponseEntity<ApiResponse<List<LabResultResponse>>> listByOrder(
            @PathVariable UUID labOrderId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listByOrder(labOrderId), "Lab results retrieved", requestId));
    }

    @PostMapping("/order-item/{labOrderItemId}/enter")
    public ResponseEntity<ApiResponse<LabResultResponse>> enter(
            @PathVariable UUID labOrderItemId,
            @Valid @RequestBody LabResultRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.enter(labOrderItemId, request), "Lab result entered", requestId));
    }

    @PutMapping("/{id}/verify")
    public ResponseEntity<ApiResponse<LabResultResponse>> verify(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.verify(id), "Lab result verified", requestId));
    }

    @PutMapping("/{id}/finalize")
    public ResponseEntity<ApiResponse<LabResultResponse>> finalize(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.finalize(id), "Lab result finalized", requestId));
    }

    @PutMapping("/{id}/amend")
    public ResponseEntity<ApiResponse<LabResultResponse>> amend(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.amend(id), "Lab result amended", requestId));
    }
}