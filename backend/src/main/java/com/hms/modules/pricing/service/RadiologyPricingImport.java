package com.hms.modules.pricing.service;

import com.hms.common.exception.BusinessValidationException;
import com.hms.security.AuthorizationService;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;

@Service
public class RadiologyPricingImport {
    private final RadiologyPricing service;
    private final AuthorizationService auth;
    private static final List<String> HEADER=List.of("Procedure ID","Scope","Branch ID","Amount","Effective Date","Reason","Base Version ID","Adjustment");
    public RadiologyPricingImport(RadiologyPricing service,AuthorizationService auth) {this.service=service;this.auth=auth;}
    public String template() {auth.requireRole("HOSPITAL_OWNER");return String.join(",",HEADER)+"\r\n";}
    public RadiologyPricing.Preview validate(MultipartFile file,String mode) throws java.io.IOException {
        auth.requireRole("HOSPITAL_OWNER");
        if(file.getSize()>2_000_000) throw new BusinessValidationException("RADIOLOGY_IMPORT_SIZE","Maximum upload size is 2 MB");
        String name=Optional.ofNullable(file.getOriginalFilename()).orElse("").toLowerCase(Locale.ROOT);
        if(!name.endsWith(".csv") && !name.endsWith(".xlsx")) throw new BusinessValidationException("RADIOLOGY_IMPORT_FORMAT","Use CSV or XLSX");
        var parsed=name.endsWith(".xlsx")?DoctorFeeWorkbookReader.read(file.getBytes()):DoctorFeeImport.parse(new String(file.getBytes(),StandardCharsets.UTF_8).replace("\uFEFF",""));
        if(parsed.isEmpty() || !parsed.getFirst().equals(HEADER)) throw new BusinessValidationException("RADIOLOGY_IMPORT_HEADER","Use the downloaded eight-column template");
        List<RadiologyPricing.Row> rows=new ArrayList<>(); List<RadiologyPricing.Result> errors=new ArrayList<>();
        String adjustment=null;
        for(int i=1;i<parsed.size();i++) {
            var c=parsed.get(i); if(c.stream().allMatch(value -> value == null || value.isBlank())) continue;
            try {
                if(c.size()!=8) throw new IllegalArgumentException("Expected eight columns");
                if(!Set.of("CENTRAL","BRANCH").contains(c.get(1))) throw new IllegalArgumentException("Scope must be CENTRAL or BRANCH");
                UUID branch=c.get(2).isBlank()?null:UUID.fromString(c.get(2));
                if((branch==null)!=c.get(1).equals("CENTRAL")) throw new IllegalArgumentException("Branch must match scope");
                String value=c.get(7).isBlank()?"EXACT":c.get(7);
                if(adjustment!=null && !adjustment.equals(value)) throw new IllegalArgumentException("Use one adjustment type per upload");
                adjustment=value;
                // UUID, decimal and timestamp fields cannot contain formulas. Text is never evaluated.
                rows.add(new RadiologyPricing.Row(UUID.fromString(c.get(0)),branch,new BigDecimal(c.get(3)),Instant.parse(c.get(4)),c.get(5),c.get(6).isBlank()?null:UUID.fromString(c.get(6))));
            } catch(RuntimeException ex) {
                errors.add(new RadiologyPricing.Result(null,null,null,null,null,List.of("Upload row "+(i+1)+": "+ex.getMessage())));
            }
        }
        if(!errors.isEmpty()) return new RadiologyPricing.Preview(null,false,errors);
        return service.preview(new RadiologyPricing.Batch(mode,adjustment,rows));
    }
    public String export(UUID branch,String view) {
        StringBuilder out=new StringBuilder(template());
        if(!Set.of("CURRENT","PENDING","UPCOMING","HISTORY").contains(view)) throw new BusinessValidationException("RADIOLOGY_EXPORT_VIEW","Use CURRENT, PENDING, UPCOMING or HISTORY");
        if(view.equals("CURRENT") || view.equals("PENDING")) {
            for(var r:service.catalog(branch,null)) {
                boolean pending=r.get("current_version_id")==null;
                if(pending!=view.equals("PENDING")) continue;
                append(out,r.get("id"),branch,view.equals("PENDING")?null:r.get("current_price"),r.get("effective_from"),"",r.get("latest_version_id"));
            }
        } else for(var r:service.history(null,branch)) {
            if(view.equals("UPCOMING") && !"SCHEDULED".equals(r.get("temporal_status"))) continue;
            append(out,r.get("service_id"),branch,r.get("price"),r.get("effective_from"),r.get("change_reason"),r.get("id"));
        }
        return out.toString();
    }
    private void append(StringBuilder out,Object procedure,UUID branch,Object price,Object at,Object reason,Object base) {
        out.append(String.join(",",List.of(cell(procedure),cell(branch==null?"CENTRAL":"BRANCH"),cell(branch),cell(price),cell(at instanceof Timestamp t?t.toInstant():at),cell(reason),cell(base),cell("EXACT")))).append("\r\n");
    }
    static String cell(Object value) {
        String text=value==null?"":value.toString();
        if(!text.isEmpty() && "=+-@\t\r\n".indexOf(text.stripLeading().isEmpty()?text.charAt(0):text.stripLeading().charAt(0))>=0) text="'"+text;
        return "\""+text.replace("\"","\"\"")+"\"";
    }
}
