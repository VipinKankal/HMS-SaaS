package com.hms.modules.patient.controller;
import com.hms.common.response.ApiResponse;import com.hms.common.web.RequestIdFilter;import com.hms.modules.patient.dto.request.PatientFamilyRelationshipRequest;import com.hms.modules.patient.dto.response.PatientFamilyRelationshipResponse;import com.hms.modules.patient.service.PatientFamilyRelationshipService;import jakarta.validation.Valid;import java.util.*;import org.springframework.http.*;import org.springframework.web.bind.annotation.*;
@io.swagger.v3.oas.annotations.tags.Tag(name = "Patients")
@RestController
@RequestMapping("/api/v1/patients/{patientId}/family-relationships")
public class PatientFamilyRelationshipController { private final PatientFamilyRelationshipService service; public PatientFamilyRelationshipController(PatientFamilyRelationshipService s){service=s;}
    @io.swagger.v3.oas.annotations.Operation(summary = "list Patient Family Relationship", description = "list Patient Family Relationship. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping public ResponseEntity<ApiResponse<List<PatientFamilyRelationshipResponse>>> list(@PathVariable UUID patientId,@RequestAttribute(name=RequestIdFilter.REQUEST_ATTRIBUTE,required=false) String rid){return ResponseEntity.ok(ApiResponse.success(service.list(patientId),"Family relationships retrieved",rid));}
    @io.swagger.v3.oas.annotations.Operation(summary = "create Patient Family Relationship", description = "create Patient Family Relationship. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping public ResponseEntity<ApiResponse<PatientFamilyRelationshipResponse>> create(@PathVariable UUID patientId,@Valid @RequestBody PatientFamilyRelationshipRequest request,@RequestAttribute(name=RequestIdFilter.REQUEST_ATTRIBUTE,required=false) String rid){return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(service.create(patientId,request),"Family relationship created",rid));}
    @io.swagger.v3.oas.annotations.Operation(summary = "remove Patient Family Relationship", description = "remove Patient Family Relationship. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @DeleteMapping("/{relationshipId}") public ResponseEntity<ApiResponse<Void>> remove(@PathVariable UUID patientId,@PathVariable UUID relationshipId,@RequestAttribute(name=RequestIdFilter.REQUEST_ATTRIBUTE,required=false) String rid){service.remove(patientId,relationshipId);return ResponseEntity.ok(ApiResponse.success(null,"Family relationship removed",rid));}}
