package com.hms.modules.patient.controller;
import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.patient.dto.request.ReceptionistPatientRegistrationRequest;
import com.hms.modules.patient.dto.response.ReceptionistPatientRegistrationResponse;
import com.hms.modules.patient.service.ReceptionistPatientRegistrationService;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/v1/receptionist/patient-registration") @io.swagger.v3.oas.annotations.tags.Tag(name="receptionist")
public class ReceptionistPatientRegistrationController {
 private final ReceptionistPatientRegistrationService service; public ReceptionistPatientRegistrationController(ReceptionistPatientRegistrationService service){this.service=service;}
 @PostMapping public ResponseEntity<ApiResponse<ReceptionistPatientRegistrationResponse>> register(@Valid @RequestBody ReceptionistPatientRegistrationRequest request,@RequestAttribute(name=RequestIdFilter.REQUEST_ATTRIBUTE,required=false) String rid){return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(service.register(request),"Patient registered",rid));}
}
