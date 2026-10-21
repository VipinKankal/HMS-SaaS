package com.hms.modules.patient.controller;
import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.common.idempotency.IdempotencyService;
import com.hms.modules.patient.dto.request.ReceptionistPatientRegistrationRequest;
import com.hms.modules.patient.dto.response.ReceptionistPatientRegistrationResponse;
import com.hms.modules.patient.service.ReceptionistPatientRegistrationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/v1/receptionist/patient-registration") @Tag(name="receptionist", description="Receptionist patient registration")
public class ReceptionistPatientRegistrationController {
 private final ReceptionistPatientRegistrationService service; private final IdempotencyService idempotency;
 public ReceptionistPatientRegistrationController(ReceptionistPatientRegistrationService service, IdempotencyService idempotency){this.service=service;this.idempotency=idempotency;}
 @PostMapping
 @Operation(summary = "Register a new patient", description = "Creates a patient record with MRN/UHID, contacts, identifiers and optional family link. Requires RECEP_PATIENT_CREATE permission. Organization, branch and registered-by are derived from authenticated context.")
 @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Patient registered successfully")
 public ResponseEntity<ApiResponse<ReceptionistPatientRegistrationResponse>> register(@Valid @RequestBody ReceptionistPatientRegistrationRequest request,@RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,@RequestAttribute(name=RequestIdFilter.REQUEST_ATTRIBUTE,required=false) String rid){
  ReceptionistPatientRegistrationResponse response = idempotencyKey == null ? service.register(request) : idempotency.execute(idempotencyKey, "RECEPTIONIST_PATIENT_REGISTRATION", "RECEP_PATIENT_CREATE", request, ReceptionistPatientRegistrationResponse.class, () -> service.register(request));
  return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response,"Patient registered",rid));
 }
}
