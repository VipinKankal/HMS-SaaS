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
@RestController @RequestMapping("/api/v1/hospital-admin/ipd-packages")
public class IpdPackageController {
 private final IpdPackageService service;
 public IpdPackageController(IpdPackageService service){this.service=service;}
    @GetMapping public ResponseEntity<ApiResponse<PageResponse<IpdPackageResponse>>> list(@RequestParam(required=false)String status,@RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="20")int size,@RequestAttribute(name=RequestIdFilter.REQUEST_ATTRIBUTE,required=false)String rid){return ResponseEntity.ok(ApiResponse.success(service.list(status,page,size),"IPD packages retrieved",rid));}
    @PostMapping public ResponseEntity<ApiResponse<IpdPackageResponse>> create(@Valid @RequestBody IpdPackageRequest request,@RequestAttribute(name=RequestIdFilter.REQUEST_ATTRIBUTE,required=false)String rid){return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(service.create(request),"IPD package created",rid));}
    @GetMapping("/{id}") public ResponseEntity<ApiResponse<IpdPackageResponse>> get(@PathVariable UUID id,@RequestAttribute(name=RequestIdFilter.REQUEST_ATTRIBUTE,required=false)String rid){return ResponseEntity.ok(ApiResponse.success(service.get(id),"IPD package retrieved",rid));}
    @PostMapping("/{id}/versions") public ResponseEntity<ApiResponse<IpdPackageResponse>> version(@PathVariable UUID id,@Valid @RequestBody IpdPackageRequest req,@RequestAttribute(name=RequestIdFilter.REQUEST_ATTRIBUTE,required=false)String rid){return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(service.newVersion(id,req),"IPD package version created",rid));}
    @GetMapping("/{id}/versions") public ResponseEntity<ApiResponse<List<IpdPackageResponse>>> history(@PathVariable UUID id,@RequestAttribute(name=RequestIdFilter.REQUEST_ATTRIBUTE,required=false)String rid){return ResponseEntity.ok(ApiResponse.success(service.history(id),"IPD package versions retrieved",rid));}
    @PostMapping("/{id}/duplicate") public ResponseEntity<ApiResponse<IpdPackageResponse>> duplicate(@PathVariable UUID id,@Valid @RequestBody DuplicateRequest req,@RequestAttribute(name=RequestIdFilter.REQUEST_ATTRIBUTE,required=false)String rid){return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(service.duplicate(id,req.name(),req.code()),"IPD package duplicated",rid));}
    @PatchMapping("/{id}/status") public ResponseEntity<ApiResponse<IpdPackageResponse>> status(@PathVariable UUID id,@Valid @RequestBody StatusRequest req,@RequestAttribute(name=RequestIdFilter.REQUEST_ATTRIBUTE,required=false)String rid){return ResponseEntity.ok(ApiResponse.success(service.status(id,req.status(),req.reason()),"IPD package status updated",rid));}
    @DeleteMapping("/{id}") public ResponseEntity<ApiResponse<IpdPackageResponse>> delete(@PathVariable UUID id,@Valid @RequestBody StatusRequest req,@RequestAttribute(name=RequestIdFilter.REQUEST_ATTRIBUTE,required=false)String rid){return ResponseEntity.ok(ApiResponse.success(service.delete(id,req.reason()),"IPD package archived",rid));}
    @DeleteMapping("/{id}/permanent") public ResponseEntity<Void> hardDelete(@PathVariable UUID id){service.hardDelete(id);return ResponseEntity.noContent().build();}
 public record DuplicateRequest(@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(min=3,max=150)String name,String code){}
 public record StatusRequest(@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Pattern(regexp="(?i)ACTIVE|INACTIVE|ARCHIVED") String status,
                             @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max=500) String reason){}
}
