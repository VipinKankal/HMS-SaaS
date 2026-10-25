package com.hms.modules.pricing.controller;

import com.hms.common.response.ApiResponse;
import com.hms.modules.pricing.service.DoctorConsultationPricing;
import com.hms.modules.pricing.service.DoctorFeeImport;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.*;

@io.swagger.v3.oas.annotations.tags.Tag(name = "pricing")
@RestController
@RequestMapping("/api/v1/owner/doctor-fees")
public class DoctorConsultationPricingController {
    private final DoctorConsultationPricing service;
    private final DoctorFeeImport imports;
    private final com.hms.modules.pricing.service.DoctorFeeAnalytics analytics;
    public DoctorConsultationPricingController(DoctorConsultationPricing service,DoctorFeeImport imports,com.hms.modules.pricing.service.DoctorFeeAnalytics analytics) {
        this.service=service; this.imports=imports;this.analytics=analytics;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "catalog Doctor Consultation Pricing", description = "catalog Doctor Consultation Pricing. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping({"","/pending","/overview"})
    public ApiResponse<Map<String,Object>> catalog(@RequestParam(required=false) UUID branchId,
            @RequestParam(required=false) String search,@RequestParam(defaultValue="false") boolean pending,
            @RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="25") int size,
            jakarta.servlet.http.HttpServletRequest request) {
        return ApiResponse.success(service.catalog(branchId,search,pending || request.getRequestURI().endsWith("/pending"),page,size),"Doctor fee status",null);
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "preview Doctor Consultation Pricing", description = "preview Doctor Consultation Pricing. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping({"/preview","/bulk-initial/preview","/initial/preview","/revisions/preview"})
    public ApiResponse<DoctorConsultationPricing.Preview> preview(@RequestBody DoctorConsultationPricing.Batch batch) {
        return ApiResponse.success(service.preview(batch),"Fee validation preview",null);
    }
    public record Publish(UUID operationId) {}
    @io.swagger.v3.oas.annotations.Operation(summary = "revision Doctor Consultation Pricing", description = "revision Doctor Consultation Pricing. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/bulk-revision/preview")
    public ApiResponse<DoctorConsultationPricing.Preview> revision(@RequestBody DoctorConsultationPricing.Revision request) {
        return ApiResponse.success(service.revision(request),"Revision preview",null);
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "publish Doctor Consultation Pricing", description = "publish Doctor Consultation Pricing. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping({"/publish","/bulk-initial/publish","/bulk-revision/publish","/import/publish"})
    public ApiResponse<Map<String,Object>> publish(@RequestBody Publish request) {
        return ApiResponse.success(service.publish(request.operationId()),"Fees published",null);
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "history Doctor Consultation Pricing", description = "history Doctor Consultation Pricing. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping({"/history","/upcoming"})
    public ApiResponse<List<Map<String,Object>>> history(@RequestParam(required=false) UUID doctorId,
            @RequestParam(required=false) UUID branchId,@RequestParam(defaultValue="0") int page,
            @RequestParam(required=false) String pricingScope,@RequestParam(required=false) String status,
            @RequestParam(required=false) java.time.Instant from,@RequestParam(required=false) java.time.Instant to,
            @RequestParam(defaultValue="50") int size,jakarta.servlet.http.HttpServletRequest request) {
        return ApiResponse.success(service.history(doctorId,branchId,request.getRequestURI().endsWith("/upcoming"),page,size,pricingScope,status,from,to),"Fee history",null);
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "template Doctor Consultation Pricing", description = "template Doctor Consultation Pricing. Service authorization checks include HOSPITAL_OWNER. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/import-template")
    public ResponseEntity<?> template(@RequestParam(defaultValue="csv") String format) {
        return "xlsx".equalsIgnoreCase(format)?xlsx("doctor-fee-template.xlsx",imports.workbook(imports.template())):csv("doctor-fee-template.csv",imports.template());
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "upload Doctor Consultation Pricing", description = "upload Doctor Consultation Pricing. Service authorization checks include HOSPITAL_OWNER. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping(value="/import/validate",consumes="multipart/form-data")
    public ApiResponse<DoctorConsultationPricing.Preview> upload(@RequestParam MultipartFile file) throws java.io.IOException {
        return ApiResponse.success(imports.validate(file),"Import validation preview",null);
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "export Doctor Consultation Pricing", description = "export Doctor Consultation Pricing. Service authorization checks include HOSPITAL_OWNER. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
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
    @io.swagger.v3.oas.annotations.Operation(summary = "analytics Doctor Consultation Pricing", description = "analytics Doctor Consultation Pricing. Service authorization checks include HOSPITAL_OWNER. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/analytics")
    public ApiResponse<Map<String,Object>> analytics(@RequestParam(required=false) UUID branchId,@RequestParam(required=false) UUID doctorId,
            @RequestParam(required=false) UUID versionId,@RequestParam(required=false) String consultationType,
            @RequestParam(required=false) java.time.Instant from,@RequestParam(required=false) java.time.Instant to) {
        return ApiResponse.success(analytics.read(branchId,doctorId,versionId,consultationType,from,to),"Pricing impact monitoring",null);
    }
}
