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
@io.swagger.v3.oas.annotations.tags.Tag(name = "Patients")
@RestController @RequestMapping("/api/v1/receptionist/patient-registration")
public class ReceptionistPatientRegistrationController {
 private final ReceptionistPatientRegistrationService service; private final IdempotencyService idempotency;
 public ReceptionistPatientRegistrationController(ReceptionistPatientRegistrationService service, IdempotencyService idempotency){this.service=service;this.idempotency=idempotency;}
    @io.swagger.v3.oas.annotations.Operation(summary = "register Receptionist Patient Registration", description = "register Receptionist Patient Registration. Service authorization checks include RECEP_PATIENT_CREATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
 @PostMapping
    public ResponseEntity<ApiResponse<ReceptionistPatientRegistrationResponse>> register(@Valid @RequestBody ReceptionistPatientRegistrationRequest request,@RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,@RequestAttribute(name=RequestIdFilter.REQUEST_ATTRIBUTE,required=false) String rid){
  ReceptionistPatientRegistrationResponse response = idempotencyKey == null ? service.register(request) : idempotency.execute(idempotencyKey, "RECEPTIONIST_PATIENT_REGISTRATION", "RECEP_PATIENT_CREATE", request, ReceptionistPatientRegistrationResponse.class, () -> service.register(request));
  return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response,"Patient registered",rid));
 }
}
