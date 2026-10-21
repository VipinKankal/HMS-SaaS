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
@io.swagger.v3.oas.annotations.tags.Tag(name = "Laboratory")
@RestController
@RequestMapping({"/api/v1/lab-results", "/api/v1/lab"})
public class LabResultController {

    private final LabResultService service;

    public LabResultController(LabResultService service) {
        this.service = service;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "get By Order Item Lab Result", description = "get By Order Item Lab Result. Service authorization checks include LAB_RESULT_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/order-item/{labOrderItemId}")
    public ResponseEntity<ApiResponse<LabResultResponse>> getByOrderItem(
            @PathVariable UUID labOrderItemId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.getByOrderItem(labOrderItemId), "Lab result retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list By Order Lab Result", description = "list By Order Lab Result. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping({"/order/{labOrderId}", "/orders/{labOrderId}/results"})
    public ResponseEntity<ApiResponse<List<LabResultResponse>>> listByOrder(
            @PathVariable UUID labOrderId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listByOrder(labOrderId), "Lab results retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "enter Lab Result", description = "enter Lab Result. Service authorization checks include LAB_RESULT_ENTER. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping({"/order-item/{labOrderItemId}/enter", "/order-items/{labOrderItemId}/results"})
    public ResponseEntity<ApiResponse<LabResultResponse>> enter(
            @PathVariable UUID labOrderItemId,
            @Valid @RequestBody LabResultRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.enter(labOrderItemId, request), "Lab result entered", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "update Lab Result", description = "update Lab Result. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PutMapping("/results/{resultId}")
    public ResponseEntity<ApiResponse<LabResultResponse>> update(
            @PathVariable UUID resultId,
            @Valid @RequestBody LabResultRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(resultId, request), "Lab result updated", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "verify Lab Result", description = "verify Lab Result. Service authorization checks include LAB_RESULT_VERIFY. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @RequestMapping(path = {"/{id}/verify", "/results/{id}/verify"},
            method = {RequestMethod.PUT, RequestMethod.POST})
    public ResponseEntity<ApiResponse<LabResultResponse>> verify(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.verify(id), "Lab result verified", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "finalize Lab Result", description = "finalize Lab Result. Service authorization checks include LAB_RESULT_FINALIZE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @RequestMapping(path = {"/{id}/finalize", "/results/{id}/finalize"},
            method = {RequestMethod.PUT, RequestMethod.POST})
    public ResponseEntity<ApiResponse<LabResultResponse>> finalize(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.finalize(id), "Lab result finalized", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "amend Lab Result", description = "amend Lab Result. Service authorization checks include LAB_RESULT_AMEND. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @RequestMapping(path = {"/{id}/amend", "/results/{id}/amend"},
            method = {RequestMethod.PUT, RequestMethod.POST})
    public ResponseEntity<ApiResponse<LabResultResponse>> amend(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.amend(id), "Lab result amended", requestId));
    }
}
