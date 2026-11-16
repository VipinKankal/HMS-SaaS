package com.hms.modules.clinical.controller;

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

import com.hms.modules.clinical.dto.request.ClinicalNoteRequest;
import com.hms.modules.clinical.dto.response.ClinicalNoteResponse;
import com.hms.modules.clinical.service.ClinicalNoteService;
import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
@RestController
@RequestMapping("/api/v1")
public class ClinicalNoteController {

    private final ClinicalNoteService service;

    public ClinicalNoteController(ClinicalNoteService service) {
        this.service = service;
    }
    @GetMapping("/opd/visits/{visitId}/clinical-notes")
    public ResponseEntity<ApiResponse<List<ClinicalNoteResponse>>> listByVisit(
            @PathVariable UUID visitId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listByVisit(visitId), "Clinical notes retrieved", requestId));
    }
    @GetMapping("/consultations/{consultationId}/notes")
    public ResponseEntity<ApiResponse<List<ClinicalNoteResponse>>> listByConsultation(
            @PathVariable UUID consultationId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listByConsultation(consultationId), "Clinical notes retrieved", requestId));
    }
    @PostMapping("/consultations/{consultationId}/notes")
    public ResponseEntity<ApiResponse<ClinicalNoteResponse>> create(
            @PathVariable UUID consultationId,
            @Valid @RequestBody ClinicalNoteRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(consultationId, request), "Clinical note created", requestId));
    }
    @PostMapping("/opd/visits/{visitId}/clinical-notes")
    public ResponseEntity<ApiResponse<ClinicalNoteResponse>> createByVisit(
            @PathVariable UUID visitId,
            @Valid @RequestBody ClinicalNoteRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.createByVisit(visitId, request), "Clinical note created", requestId));
    }
    @PutMapping("/clinical-notes/{noteId}")
    public ResponseEntity<ApiResponse<ClinicalNoteResponse>> update(
            @PathVariable UUID noteId,
            @Valid @RequestBody ClinicalNoteRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(noteId, request), "Clinical note updated", requestId));
    }
    @PostMapping("/clinical-notes/{noteId}/finalize")
    public ResponseEntity<ApiResponse<ClinicalNoteResponse>> finalize(
            @PathVariable UUID noteId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.finalize(noteId), "Clinical note finalized", requestId));
    }
    @PostMapping("/clinical-notes/{noteId}/amend")
    public ResponseEntity<ApiResponse<ClinicalNoteResponse>> amend(
            @PathVariable UUID noteId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.amend(noteId), "Clinical note amended", requestId));
    }
}
