package com.hms.modules.ipdpackage.controller;
import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.ipdpackage.dto.*;
import com.hms.modules.ipdpackage.service.IpdPackageService;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.*;
@io.swagger.v3.oas.annotations.tags.Tag(name = "ipdpackage")
@RestController @RequestMapping("/api/v1/hospital-admin/ipd-packages")
public class IpdPackageController {
 private final IpdPackageService service;
 public IpdPackageController(IpdPackageService service){this.service=service;}
    @io.swagger.v3.oas.annotations.Operation(summary = "list Ipd Package", description = "list Ipd Package. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping public ResponseEntity<ApiResponse<PageResponse<IpdPackageResponse>>> list(@RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="20")int size,@RequestAttribute(name=RequestIdFilter.REQUEST_ATTRIBUTE,required=false)String rid){return ResponseEntity.ok(ApiResponse.success(service.list(page,size),"IPD packages retrieved",rid));}
    @io.swagger.v3.oas.annotations.Operation(summary = "create Ipd Package", description = "create Ipd Package. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping public ResponseEntity<ApiResponse<IpdPackageResponse>> create(@Valid @RequestBody IpdPackageRequest request,@RequestAttribute(name=RequestIdFilter.REQUEST_ATTRIBUTE,required=false)String rid){return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(service.create(request),"IPD package created",rid));}
    @io.swagger.v3.oas.annotations.Operation(summary = "get Ipd Package", description = "get Ipd Package. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{id}") public ResponseEntity<ApiResponse<IpdPackageResponse>> get(@PathVariable UUID id,@RequestAttribute(name=RequestIdFilter.REQUEST_ATTRIBUTE,required=false)String rid){return ResponseEntity.ok(ApiResponse.success(service.get(id),"IPD package retrieved",rid));}
    @io.swagger.v3.oas.annotations.Operation(summary = "version Ipd Package", description = "version Ipd Package. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping("/{id}/versions") public ResponseEntity<ApiResponse<IpdPackageResponse>> version(@PathVariable UUID id,@Valid @RequestBody IpdPackageRequest req,@RequestAttribute(name=RequestIdFilter.REQUEST_ATTRIBUTE,required=false)String rid){return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(service.newVersion(id,req),"IPD package version created",rid));}
    @io.swagger.v3.oas.annotations.Operation(summary = "history Ipd Package", description = "history Ipd Package. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{id}/versions") public ResponseEntity<ApiResponse<List<IpdPackageResponse>>> history(@PathVariable UUID id,@RequestAttribute(name=RequestIdFilter.REQUEST_ATTRIBUTE,required=false)String rid){return ResponseEntity.ok(ApiResponse.success(service.history(id),"IPD package versions retrieved",rid));}
    @io.swagger.v3.oas.annotations.Operation(summary = "duplicate Ipd Package", description = "duplicate Ipd Package. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping("/{id}/duplicate") public ResponseEntity<ApiResponse<IpdPackageResponse>> duplicate(@PathVariable UUID id,@Valid @RequestBody DuplicateRequest req,@RequestAttribute(name=RequestIdFilter.REQUEST_ATTRIBUTE,required=false)String rid){return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(service.duplicate(id,req.name(),req.code()),"IPD package duplicated",rid));}
    @io.swagger.v3.oas.annotations.Operation(summary = "status Ipd Package", description = "status Ipd Package. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PatchMapping("/{id}/status") public ResponseEntity<ApiResponse<IpdPackageResponse>> status(@PathVariable UUID id,@Valid @RequestBody StatusRequest req,@RequestAttribute(name=RequestIdFilter.REQUEST_ATTRIBUTE,required=false)String rid){return ResponseEntity.ok(ApiResponse.success(service.status(id,req.status()),"IPD package status updated",rid));}
 public record DuplicateRequest(@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(min=3,max=150)String name,@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Pattern(regexp="[A-Za-z0-9_-]{1,50}")String code){}
 public record StatusRequest(@jakarta.validation.constraints.NotBlank String status){}
}
