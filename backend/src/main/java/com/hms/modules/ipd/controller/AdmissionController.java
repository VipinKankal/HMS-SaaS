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
import com.hms.modules.ipd.dto.request.CoveringDoctorAuthorizationRequest;
import com.hms.modules.ipd.dto.request.CoveringDoctorRevocationRequest;
import com.hms.modules.ipd.dto.request.DischargeRequest;
import com.hms.modules.ipd.dto.request.DischargeClearanceDecisionRequest;
import com.hms.modules.ipd.dto.request.MedicalClearanceReviewRequest;
import com.hms.modules.ipd.dto.response.AdmissionDoctorResponse;
import com.hms.modules.ipd.dto.response.AdmissionResponse;
import com.hms.modules.ipd.dto.response.BedAssignmentResponse;
import com.hms.modules.ipd.dto.response.BedTransferHistoryResponse;
import com.hms.modules.ipd.dto.response.CoveringDoctorAuthorizationResponse;
import com.hms.modules.ipd.dto.response.DischargeResponse;
import com.hms.modules.ipd.dto.response.DischargeWorkflowResponse;
import com.hms.modules.ipd.dto.response.MedicalClearanceDetailsResponse;
import com.hms.modules.ipd.service.AdmissionDoctorService;
import com.hms.modules.ipd.service.AdmissionService;
import com.hms.modules.ipd.service.BedAssignmentService;
import com.hms.modules.ipd.service.DischargeService;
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
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<AdmissionResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                admissionService.get(id), "Admission retrieved", requestId));
    }
    @PostMapping
    public ResponseEntity<ApiResponse<AdmissionResponse>> create(
            @Valid @RequestBody AdmissionRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                admissionService.create(request), "Admission created", requestId));
    }
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<AdmissionResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody AdmissionRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                admissionService.update(id, request), "Admission updated", requestId));
    }
    @PostMapping("/{id}/status")
    public ResponseEntity<ApiResponse<AdmissionResponse>> changeStatus(
            @PathVariable UUID id,
            @Valid @RequestBody AdmissionStatusRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                admissionService.changeStatus(id, request.status()), "Admission status changed", requestId));
    }
    @PostMapping("/{id}/bed-assignment")
    public ResponseEntity<ApiResponse<BedAssignmentResponse>> assignBed(
            @PathVariable UUID id,
            @Valid @RequestBody BedAssignmentRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                bedAssignmentService.assignBed(id, request), "Bed assigned", requestId));
    }
    @GetMapping("/{id}/bed-assignment")
    public ResponseEntity<ApiResponse<BedAssignmentResponse>> activeBedAssignment(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                bedAssignmentService.activeAssignment(id), "Active bed assignment retrieved", requestId));
    }
    @GetMapping("/{id}/bed-transfer-history")
    public ResponseEntity<ApiResponse<List<BedTransferHistoryResponse>>> bedTransferHistory(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                bedAssignmentService.transferHistory(id), "Bed transfer history retrieved", requestId));
    }
    @PostMapping("/{id}/bed-transfer")
    public ResponseEntity<ApiResponse<BedAssignmentResponse>> transferBed(
            @PathVariable UUID id,
            @Valid @RequestBody BedAssignmentRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                bedAssignmentService.transferBed(id, request), "Bed transferred", requestId));
    }
    @PostMapping("/{id}/bed-release")
    public ResponseEntity<ApiResponse<BedAssignmentResponse>> releaseBed(
            @PathVariable UUID id,
            @RequestBody(required = false) BedReleaseRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                bedAssignmentService.releaseBed(id, request), "Bed released", requestId));
    }
    @GetMapping("/{id}/doctors")
    public ResponseEntity<ApiResponse<List<AdmissionDoctorResponse>>> listDoctors(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                admissionDoctorService.list(id), "Admission doctors retrieved", requestId));
    }
    @PostMapping("/{id}/doctors")
    public ResponseEntity<ApiResponse<AdmissionDoctorResponse>> addDoctor(
            @PathVariable UUID id,
            @Valid @RequestBody AdmissionDoctorRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                admissionDoctorService.add(id, request), "Admission doctor assigned", requestId));
    }
    @DeleteMapping("/{id}/doctors/{doctorId}")
    public ResponseEntity<ApiResponse<AdmissionDoctorResponse>> removeDoctor(
            @PathVariable UUID id,
            @PathVariable UUID doctorId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                admissionDoctorService.remove(id, doctorId), "Admission doctor removed", requestId));
    }
    @PostMapping("/{id}/discharge")
    public ResponseEntity<ApiResponse<DischargeResponse>> createDischarge(
            @PathVariable UUID id,
            @Valid @RequestBody DischargeRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                dischargeService.create(id, request), "Discharge created", requestId));
    }
    @GetMapping("/{id}/discharge")
    public ResponseEntity<ApiResponse<DischargeResponse>> getDischarge(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                dischargeService.get(id), "Discharge retrieved", requestId));
    }

    @GetMapping("/{id}/discharge/workflow")
    public ResponseEntity<ApiResponse<DischargeWorkflowResponse>> dischargeWorkflow(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                dischargeService.workflow(id), "Discharge workflow retrieved", requestId));
    }

    @PostMapping("/{id}/discharge/clearances/{clearanceType}")
    public ResponseEntity<ApiResponse<DischargeWorkflowResponse>> decideDischargeClearance(
            @PathVariable UUID id,
            @PathVariable String clearanceType,
            @Valid @RequestBody DischargeClearanceDecisionRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                dischargeService.decideClearance(id, clearanceType, request),
                "Discharge clearance recorded", requestId));
    }

    @GetMapping("/{id}/discharge/medical-clearance")
    public ResponseEntity<ApiResponse<MedicalClearanceDetailsResponse>> medicalClearanceDetails(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                dischargeService.medicalClearanceDetails(id), "Medical clearance retrieved", requestId));
    }

    @PostMapping("/{id}/discharge/medical-clearance/decision")
    public ResponseEntity<ApiResponse<DischargeWorkflowResponse>> decideMedicalClearance(
            @PathVariable UUID id,
            @Valid @RequestBody DischargeClearanceDecisionRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                dischargeService.decideClearance(id, "MEDICAL", request),
                "Medical clearance decision recorded", requestId));
    }

    @PostMapping("/{id}/discharge/medical-clearance/re-review")
    public ResponseEntity<ApiResponse<DischargeWorkflowResponse>> requestMedicalReReview(
            @PathVariable UUID id,
            @Valid @RequestBody MedicalClearanceReviewRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                dischargeService.requestMedicalReReview(id, request),
                "Medical re-review requested", requestId));
    }

    @GetMapping("/{id}/discharge/medical-clearance/covering-doctors")
    public ResponseEntity<ApiResponse<List<CoveringDoctorAuthorizationResponse>>> coveringDoctors(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                dischargeService.coveringDoctorAuthorizations(id),
                "Covering doctor authorizations retrieved", requestId));
    }

    @PostMapping("/{id}/discharge/medical-clearance/covering-doctors")
    public ResponseEntity<ApiResponse<CoveringDoctorAuthorizationResponse>> authorizeCoveringDoctor(
            @PathVariable UUID id,
            @Valid @RequestBody CoveringDoctorAuthorizationRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                dischargeService.authorizeCoveringDoctor(id, request),
                "Covering doctor authorized", requestId));
    }

    @DeleteMapping("/{id}/discharge/medical-clearance/covering-doctors/{authorizationId}")
    public ResponseEntity<ApiResponse<CoveringDoctorAuthorizationResponse>> revokeCoveringDoctor(
            @PathVariable UUID id,
            @PathVariable UUID authorizationId,
            @Valid @RequestBody CoveringDoctorRevocationRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                dischargeService.revokeCoveringDoctorAuthorization(id, authorizationId, request),
                "Covering doctor authorization revoked", requestId));
    }
}
