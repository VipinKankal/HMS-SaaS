package com.hms.modules.ipd.controller;




import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.ipd.dto.request.AdmissionDoctorRequest;
import com.hms.modules.ipd.dto.request.AdmissionRequest;
import com.hms.modules.ipd.dto.request.AdmissionStatusRequest;
import com.hms.modules.ipd.dto.request.BedAssignmentRequest;
import com.hms.modules.ipd.dto.request.BedReleaseRequest;
import com.hms.modules.ipd.dto.request.DischargeRequest;
import com.hms.modules.ipd.dto.response.AdmissionDoctorResponse;
import com.hms.modules.ipd.dto.response.AdmissionResponse;
import com.hms.modules.ipd.dto.response.BedAssignmentResponse;
import com.hms.modules.ipd.dto.response.DischargeResponse;
import com.hms.modules.ipd.service.AdmissionDoctorService;
import com.hms.modules.ipd.service.AdmissionService;
import com.hms.modules.ipd.service.BedAssignmentService;
import com.hms.modules.ipd.service.DischargeService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "Inpatient Care")
@RestController
@RequestMapping("/api/v1/admissions")
public class AdmissionController {

    private final AdmissionService admissionService;
    private final BedAssignmentService bedAssignmentService;
    private final DischargeService dischargeService;
    private final AdmissionDoctorService admissionDoctorService;

    public AdmissionController(AdmissionService admissionService,
                               BedAssignmentService bedAssignmentService,
                               DischargeService dischargeService,
                               AdmissionDoctorService admissionDoctorService) {
        this.admissionService = admissionService;
        this.bedAssignmentService = bedAssignmentService;
        this.dischargeService = dischargeService;
        this.admissionDoctorService = admissionDoctorService;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Admission", description = "list Admission. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<AdmissionResponse>>> list(
            @RequestParam(required = false) UUID patientId,
            @RequestParam(required = false) UUID doctorId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                admissionService.list(patientId, doctorId, status, page, size),
                "Admissions retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "get Admission", description = "get Admission. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<AdmissionResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                admissionService.get(id), "Admission retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "create Admission", description = "create Admission. Service authorization checks include IPD_ADMISSION_CREATE, IPD_BED_ASSIGN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping
    public ResponseEntity<ApiResponse<AdmissionResponse>> create(
            @Valid @RequestBody AdmissionRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                admissionService.create(request), "Admission created", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "update Admission", description = "update Admission. Service authorization checks include IPD_ADMISSION_UPDATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<AdmissionResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody AdmissionRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                admissionService.update(id, request), "Admission updated", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "change Status Admission", description = "change Status Admission. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{id}/status")
    public ResponseEntity<ApiResponse<AdmissionResponse>> changeStatus(
            @PathVariable UUID id,
            @Valid @RequestBody AdmissionStatusRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                admissionService.changeStatus(id, request.status()), "Admission status changed", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "assign Bed Admission", description = "assign Bed Admission. Service authorization checks include IPD_BED_ASSIGN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping("/{id}/bed-assignment")
    public ResponseEntity<ApiResponse<BedAssignmentResponse>> assignBed(
            @PathVariable UUID id,
            @Valid @RequestBody BedAssignmentRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                bedAssignmentService.assignBed(id, request), "Bed assigned", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "transfer Bed Admission", description = "transfer Bed Admission. Service authorization checks include IPD_BED_TRANSFER. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{id}/bed-transfer")
    public ResponseEntity<ApiResponse<BedAssignmentResponse>> transferBed(
            @PathVariable UUID id,
            @Valid @RequestBody BedAssignmentRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                bedAssignmentService.transferBed(id, request), "Bed transferred", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "release Bed Admission", description = "release Bed Admission. Service authorization checks include IPD_BED_RELEASE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{id}/bed-release")
    public ResponseEntity<ApiResponse<BedAssignmentResponse>> releaseBed(
            @PathVariable UUID id,
            @RequestBody(required = false) BedReleaseRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                bedAssignmentService.releaseBed(id, request), "Bed released", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Doctors Admission", description = "list Doctors Admission. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{id}/doctors")
    public ResponseEntity<ApiResponse<List<AdmissionDoctorResponse>>> listDoctors(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                admissionDoctorService.list(id), "Admission doctors retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "add Doctor Admission", description = "add Doctor Admission. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping("/{id}/doctors")
    public ResponseEntity<ApiResponse<AdmissionDoctorResponse>> addDoctor(
            @PathVariable UUID id,
            @Valid @RequestBody AdmissionDoctorRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                admissionDoctorService.add(id, request), "Admission doctor assigned", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "remove Doctor Admission", description = "remove Doctor Admission. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @DeleteMapping("/{id}/doctors/{doctorId}")
    public ResponseEntity<ApiResponse<AdmissionDoctorResponse>> removeDoctor(
            @PathVariable UUID id,
            @PathVariable UUID doctorId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                admissionDoctorService.remove(id, doctorId), "Admission doctor removed", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "create Discharge Admission", description = "create Discharge Admission. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping("/{id}/discharge")
    public ResponseEntity<ApiResponse<DischargeResponse>> createDischarge(
            @PathVariable UUID id,
            @Valid @RequestBody DischargeRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                dischargeService.create(id, request), "Discharge created", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "get Discharge Admission", description = "get Discharge Admission. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{id}/discharge")
    public ResponseEntity<ApiResponse<DischargeResponse>> getDischarge(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                dischargeService.get(id), "Discharge retrieved", requestId));
    }
}
