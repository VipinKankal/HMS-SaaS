package com.hms.modules.dicom.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.dicom.dto.request.PacsInstanceRequest;
import com.hms.modules.dicom.dto.request.PacsStudyRegistrationRequest;
import com.hms.modules.dicom.dto.response.DicomInstanceResponse;
import com.hms.modules.dicom.dto.response.DicomSeriesResponse;
import com.hms.modules.dicom.dto.response.DicomStudyDetailResponse;
import com.hms.modules.dicom.dto.response.PacsHealthResponse;
import com.hms.modules.dicom.dto.response.PacsViewerResponse;
import com.hms.modules.dicom.service.PacsService;
/**
 * DICOM/PACS endpoints (§33, §59). All operations are authenticated, tenant-scoped,
 * feature-gated and audited by {@link PacsService}.
 */
@io.swagger.v3.oas.annotations.tags.Tag(name = "DICOM & PACS")
@RestController
@RequestMapping({"/api/v1/pacs", "/api/v1/dicom"})
public class PacsController {

    private final PacsService service;

    public PacsController(PacsService service) {
        this.service = service;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "register Study Pacs", description = "register Study Pacs. Service authorization checks include PACS_STUDY_CREATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping("/studies")
    public ResponseEntity<ApiResponse<DicomStudyDetailResponse>> registerStudy(
            @Valid @RequestBody PacsStudyRegistrationRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.registerStudy(request), "PACS study registered", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list By Radiology Study Pacs", description = "list By Radiology Study Pacs. Service authorization checks include PACS_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/studies")
    public ResponseEntity<ApiResponse<List<DicomStudyDetailResponse>>> listByRadiologyStudy(
            @RequestParam(required = false) UUID radiologyStudyId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        List<DicomStudyDetailResponse> studies = radiologyStudyId == null
                ? service.listStudies()
                : service.listByRadiologyStudy(radiologyStudyId);
        return ResponseEntity.ok(ApiResponse.success(studies, "PACS studies retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "get Study Pacs", description = "get Study Pacs. Service authorization checks include PACS_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/studies/{dicomStudyId}")
    public ResponseEntity<ApiResponse<DicomStudyDetailResponse>> getStudy(
            @PathVariable UUID dicomStudyId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.getStudy(dicomStudyId), "PACS study retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "sync Study Pacs", description = "sync Study Pacs. Service authorization checks include PACS_STUDY_SYNC. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/studies/{dicomStudyId}/sync")
    public ResponseEntity<ApiResponse<DicomStudyDetailResponse>> syncStudy(
            @PathVariable UUID dicomStudyId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.syncStudy(dicomStudyId), "PACS study synchronized", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Series Pacs", description = "list Series Pacs. Service authorization checks include PACS_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/studies/{dicomStudyId}/series")
    public ResponseEntity<ApiResponse<List<DicomSeriesResponse>>> listSeries(
            @PathVariable UUID dicomStudyId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listSeries(dicomStudyId), "DICOM series retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Instances Pacs", description = "list Instances Pacs. Service authorization checks include PACS_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/studies/{dicomStudyId}/series/{seriesInstanceUid}/instances")
    public ResponseEntity<ApiResponse<List<DicomInstanceResponse>>> listInstances(
            @PathVariable UUID dicomStudyId,
            @PathVariable String seriesInstanceUid,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listInstances(dicomStudyId, seriesInstanceUid), "DICOM instances retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Instances By Series Pacs", description = "list Instances By Series Pacs. Service authorization checks include PACS_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/series/{seriesId}/instances")
    public ResponseEntity<ApiResponse<List<DicomInstanceResponse>>> listInstancesBySeries(
            @PathVariable String seriesId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listInstancesBySeries(seriesId), "DICOM instances retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "fetch Instance Pacs", description = "fetch Instance Pacs. Service authorization checks include PACS_STUDY_SYNC. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping("/studies/{dicomStudyId}/instances")
    public ResponseEntity<ApiResponse<DicomInstanceResponse>> fetchInstance(
            @PathVariable UUID dicomStudyId,
            @Valid @RequestBody PacsInstanceRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.fetchInstance(dicomStudyId, request.seriesInstanceUid(), request.sopInstanceUid()),
                "DICOM instance retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "get Viewer Url Pacs", description = "get Viewer Url Pacs. Service authorization checks include PACS_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/studies/{dicomStudyId}/viewer")
    public ResponseEntity<ApiResponse<PacsViewerResponse>> getViewerUrl(
            @PathVariable UUID dicomStudyId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.getViewerUrl(dicomStudyId), "PACS viewer access granted", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "health Pacs", description = "health Pacs. Service authorization checks include PACS_HEALTH_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/health")
    public ResponseEntity<ApiResponse<PacsHealthResponse>> health(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.healthCheck(), "PACS health retrieved", requestId));
    }
}
