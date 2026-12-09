package com.hms.modules.pricing.controller;

import com.hms.common.response.ApiResponse;
import com.hms.modules.pricing.service.DoctorConsultationPricing;
import com.hms.modules.pricing.service.DoctorFeeImport;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.*;

@RestController
@RequestMapping("/api/v1/owner/doctor-fees")
public class DoctorConsultationPricingController {
    private final DoctorConsultationPricing service;
    private final DoctorFeeImport imports;
    private final com.hms.modules.pricing.service.DoctorFeeAnalytics analytics;
    public DoctorConsultationPricingController(DoctorConsultationPricing service,DoctorFeeImport imports,com.hms.modules.pricing.service.DoctorFeeAnalytics analytics) {
        this.service=service; this.imports=imports;this.analytics=analytics;
    }
    @GetMapping("/drafts")
    public ApiResponse<List<DoctorConsultationPricing.Draft>> drafts() {
        return ApiResponse.success(service.drafts(),"Doctor fee drafts",null);
    }
    @PostMapping("/drafts")
    public ResponseEntity<ApiResponse<DoctorConsultationPricing.Preview>> saveDraft(
            @RequestBody DoctorConsultationPricing.Batch batch) {
        var result=service.preview(batch);
        return ResponseEntity.status(result.valid()?HttpStatus.CREATED:HttpStatus.UNPROCESSABLE_CONTENT)
                .body(ApiResponse.success(result,"Doctor fee draft saved",null));
    }
    @GetMapping("/drafts/{id}")
    public ApiResponse<DoctorConsultationPricing.Draft> draft(@PathVariable UUID id) {
        return ApiResponse.success(service.draft(id),"Doctor fee draft",null);
    }
    @PutMapping("/drafts/{id}")
    public ApiResponse<DoctorConsultationPricing.Preview> updateDraft(
            @PathVariable UUID id,@RequestBody DoctorConsultationPricing.Batch batch) {
        return ApiResponse.success(service.updateDraft(id,batch),"Doctor fee draft updated",null);
    }
    @PostMapping("/drafts/{id}/publish")
    public ApiResponse<Map<String,Object>> publishDraft(@PathVariable UUID id) {
        return ApiResponse.success(service.publish(id),"Fees published",null);
    }
    public record Deactivate(String consultationType) {}
    @PostMapping("/{versionId}/deactivate")
    public ApiResponse<Map<String,Object>> deactivate(@PathVariable UUID versionId,
            @RequestBody(required=false) Deactivate request) {
        return ApiResponse.success(service.deactivate(versionId,request==null?null:request.consultationType()),
                "Future consultation pricing deactivated",null);
    }
    @GetMapping({"","/pending","/overview"})
    public ApiResponse<Map<String,Object>> catalog(@RequestParam(required=false) UUID branchId,
            @RequestParam(required=false) String search,@RequestParam(defaultValue="false") boolean pending,
            @RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="25") int size,
            jakarta.servlet.http.HttpServletRequest request) {
        return ApiResponse.success(service.catalog(branchId,search,pending || request.getRequestURI().endsWith("/pending"),page,size),"Doctor fee status",null);
    }
    @PostMapping({"/preview","/bulk-initial/preview","/initial/preview","/revisions/preview"})
    public ApiResponse<DoctorConsultationPricing.Preview> preview(@RequestBody DoctorConsultationPricing.Batch batch) {
        return ApiResponse.success(service.preview(batch),"Fee validation preview",null);
    }
    public record Publish(UUID operationId) {}
    @PostMapping("/bulk-revision/preview")
    public ApiResponse<DoctorConsultationPricing.Preview> revision(@RequestBody DoctorConsultationPricing.Revision request) {
        return ApiResponse.success(service.revision(request),"Revision preview",null);
    }
    @PostMapping({"/publish","/bulk-initial/publish","/bulk-revision/publish","/import/publish"})
    public ApiResponse<Map<String,Object>> publish(@RequestBody Publish request) {
        return ApiResponse.success(service.publish(request.operationId()),"Fees published",null);
    }
    @GetMapping({"/history","/upcoming"})
    public ApiResponse<List<Map<String,Object>>> history(@RequestParam(required=false) UUID doctorId,
            @RequestParam(required=false) UUID branchId,@RequestParam(defaultValue="0") int page,
            @RequestParam(required=false) String pricingScope,@RequestParam(required=false) String status,
            @RequestParam(required=false) java.time.Instant from,@RequestParam(required=false) java.time.Instant to,
            @RequestParam(defaultValue="50") int size,jakarta.servlet.http.HttpServletRequest request) {
        return ApiResponse.success(service.history(doctorId,branchId,request.getRequestURI().endsWith("/upcoming"),page,size,pricingScope,status,from,to),"Fee history",null);
    }
    @GetMapping("/import-template")
    public ResponseEntity<?> template(@RequestParam(defaultValue="csv") String format) {
        return "xlsx".equalsIgnoreCase(format)?xlsx("doctor-fee-template.xlsx",imports.workbook(imports.template())):csv("doctor-fee-template.csv",imports.template());
    }
    @PostMapping(value="/import/validate",consumes="multipart/form-data")
    public ApiResponse<DoctorConsultationPricing.Preview> upload(@RequestParam MultipartFile file) throws java.io.IOException {
        return ApiResponse.success(imports.validate(file),"Import validation preview",null);
    }
    @GetMapping("/export")
    public ResponseEntity<?> export(@RequestParam(required=false) UUID doctorId,@RequestParam(required=false) UUID branchId,
            @RequestParam(defaultValue="HISTORY") String view,@RequestParam(required=false) String pricingScope,
            @RequestParam(defaultValue="csv") String format,
            @RequestParam(required=false) java.time.Instant from,@RequestParam(required=false) java.time.Instant to) {
        String data=imports.export(doctorId,branchId,view,pricingScope,from,to);
        return "xlsx".equalsIgnoreCase(format)?xlsx("doctor-fees.xlsx",imports.workbook(data)):csv("doctor-fees.csv",data);
    }
    private ResponseEntity<String> csv(String name,String body) {
        return ResponseEntity.ok().header("Content-Disposition","attachment; filename=\""+name+"\"")
                .header("Content-Type","text/csv; charset=UTF-8").body(body);
    }
    private ResponseEntity<byte[]> xlsx(String name,byte[] body) {
        return ResponseEntity.ok().header("Content-Disposition","attachment; filename=\""+name+"\"")
            .header("Content-Type","application/vnd.openxmlformats-officedocument.spreadsheetml.sheet").body(body);
    }
    @GetMapping("/analytics")
    public ApiResponse<Map<String,Object>> analytics(@RequestParam(required=false) UUID branchId,@RequestParam(required=false) UUID doctorId,
            @RequestParam(required=false) UUID versionId,@RequestParam(required=false) String consultationType,
            @RequestParam(required=false) java.time.Instant from,@RequestParam(required=false) java.time.Instant to) {
        return ApiResponse.success(analytics.read(branchId,doctorId,versionId,consultationType,from,to),"Pricing impact monitoring",null);
    }
}
