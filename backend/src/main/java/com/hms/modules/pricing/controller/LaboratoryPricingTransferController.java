package com.hms.modules.pricing.controller;

import com.hms.modules.pricing.service.LaboratoryPricingTransfer;
import com.hms.common.response.ApiResponse;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/laboratory/pricing")
@io.swagger.v3.oas.annotations.tags.Tag(name="pricing")
public class LaboratoryPricingTransferController {
    private final LaboratoryPricingTransfer transfer;
    public LaboratoryPricingTransferController(LaboratoryPricingTransfer transfer) { this.transfer=transfer; }
    @GetMapping("/template")
    public ResponseEntity<byte[]> template(@RequestParam(defaultValue="csv") String format) {
        return download(transfer.template(),format,"laboratory-pricing-template");
    }
    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@RequestParam(required=false) UUID branchId,
            @RequestParam(defaultValue="CURRENT") String view,@RequestParam(defaultValue="csv") String format) {
        return download(transfer.export(branchId,view),format,"laboratory-pricing");
    }
    @PostMapping(value="/import/preview",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public Object preview(@RequestParam MultipartFile file) throws java.io.IOException {
        return ApiResponse.success(transfer.validate(file),"Import preview; confirm publication separately",null);
    }
    private ResponseEntity<byte[]> download(String csv,String format,String name) {
        if(!format.equals("csv") && !format.equals("xlsx"))
            throw new com.hms.common.exception.BusinessValidationException("LAB_EXPORT_FORMAT","Use csv or xlsx");
        boolean workbook=format.equals("xlsx");
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=\""+name+"."+format+"\"")
            .contentType(MediaType.parseMediaType(workbook?"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet":"text/csv;charset=UTF-8"))
            .body(workbook?transfer.workbook(csv):csv.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
}
