package com.hms.modules.laboratory.controller;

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
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.laboratory.dto.request.LabResultRequest;
import com.hms.modules.laboratory.dto.response.LabResultResponse;
import com.hms.modules.laboratory.service.LabResultService;
@RestController
@RequestMapping({"/api/v1/lab-results", "/api/v1/lab"})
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
    @GetMapping({"/order/{labOrderId}", "/orders/{labOrderId}/results"})
    public ResponseEntity<ApiResponse<List<LabResultResponse>>> listByOrder(
            @PathVariable UUID labOrderId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listByOrder(labOrderId), "Lab results retrieved", requestId));
    }
    @PostMapping({"/order-item/{labOrderItemId}/enter", "/order-items/{labOrderItemId}/results"})
    public ResponseEntity<ApiResponse<LabResultResponse>> enter(
            @PathVariable UUID labOrderItemId,
            @Valid @RequestBody LabResultRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.enter(labOrderItemId, request), "Lab result entered", requestId));
    }
    @PutMapping("/results/{resultId}")
    public ResponseEntity<ApiResponse<LabResultResponse>> update(
            @PathVariable UUID resultId,
            @Valid @RequestBody LabResultRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(resultId, request), "Lab result updated", requestId));
    }
    @RequestMapping(path = {"/{id}/verify", "/results/{id}/verify"},
            method = {RequestMethod.PUT, RequestMethod.POST})
    public ResponseEntity<ApiResponse<LabResultResponse>> verify(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.verify(id), "Lab result verified", requestId));
    }
    @RequestMapping(path = {"/{id}/finalize", "/results/{id}/finalize"},
            method = {RequestMethod.PUT, RequestMethod.POST})
    public ResponseEntity<ApiResponse<LabResultResponse>> finalize(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.finalize(id), "Lab result finalized", requestId));
    }
    @RequestMapping(path = {"/{id}/amend", "/results/{id}/amend"},
            method = {RequestMethod.PUT, RequestMethod.POST})
    public ResponseEntity<ApiResponse<LabResultResponse>> amend(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.amend(id), "Lab result amended", requestId));
    }
}
