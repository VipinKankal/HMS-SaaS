package com.hms.modules.pricing.service;

import com.hms.common.exception.BusinessValidationException;
import com.hms.security.AuthorizationService;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;

@Service
public class DoctorFeeImport {
    private final DoctorConsultationPricing service;
    private final AuthorizationService auth;
    public DoctorFeeImport(DoctorConsultationPricing service,AuthorizationService auth) { this.service=service; this.auth=auth; }
    public String template() { auth.requireRole("HOSPITAL_OWNER"); return "Doctor ID,Pricing Scope,Branch,New Consultation Fee,Follow-up Fee,Follow-up Validity Days,New Effective Date,Follow-up Effective Date,Reason,Base Version ID\r\n"; }
    public byte[] workbook(String csv) {auth.requireRole("HOSPITAL_OWNER"); return DoctorFeeWorkbookReader.write(parse(csv));}
    public DoctorConsultationPricing.Preview validate(MultipartFile file) throws java.io.IOException {
        auth.requireRole("HOSPITAL_OWNER");
        if(file.getSize()>2_000_000) throw new BusinessValidationException("FEE_IMPORT_TOO_LARGE","Maximum file size is 2 MB");
        String name=file.getOriginalFilename()==null?"":file.getOriginalFilename().toLowerCase(Locale.ROOT);
        if(!name.endsWith(".csv") && !name.endsWith(".xlsx"))
            throw new BusinessValidationException("FEE_IMPORT_FORMAT","Upload UTF-8 CSV or XLSX using the template");
        List<List<String>> parsed=name.endsWith(".xlsx")?DoctorFeeWorkbookReader.read(file.getBytes()):parse(new String(file.getBytes(),StandardCharsets.UTF_8).replace("\uFEFF",""));
        if(parsed.isEmpty() || !String.join(",",parsed.getFirst()).equals(template().trim()))
            throw new BusinessValidationException("FEE_IMPORT_HEADERS","Use the downloaded template, including Base Version ID");
        List<DoctorConsultationPricing.FeeRow> rows=new ArrayList<>();
        List<DoctorConsultationPricing.RowResult> errors=new ArrayList<>();
        for(int i=1;i<parsed.size();i++) {
            var cells=parsed.get(i);
            if(cells.stream().allMatch(cell -> cell == null || cell.isBlank())) continue;
            try {
                if(cells.size()!=10) throw new IllegalArgumentException("Expected 10 columns");
                String scope=cells.get(1);
                if(!Set.of("CENTRAL","BRANCH_OVERRIDE").contains(scope)) throw new IllegalArgumentException("Pricing Scope: CENTRAL or BRANCH_OVERRIDE required");
                UUID branch=cells.get(2).isBlank()?null:UUID.fromString(cells.get(2));
                if(scope.equals("CENTRAL") && branch!=null || scope.equals("BRANCH_OVERRIDE") && branch==null)
                    throw new IllegalArgumentException("Branch must match Pricing Scope");
                rows.add(new DoctorConsultationPricing.FeeRow(UUID.fromString(cells.get(0)),branch,new BigDecimal(cells.get(3)),
                    new BigDecimal(cells.get(4)),Instant.parse(cells.get(6)),cells.get(8),cells.get(9).isBlank()?null:UUID.fromString(cells.get(9)),
                    Integer.valueOf(cells.get(5)),Instant.parse(cells.get(7))));
            } catch(RuntimeException ex) { errors.add(new DoctorConsultationPricing.RowResult(i,null,List.of("CSV row "+(i+1)+": "+ex.getMessage()))); }
        }
        if(!errors.isEmpty()) return new DoctorConsultationPricing.Preview(null,false,errors);
        return service.preview(new DoctorConsultationPricing.Batch("IMPORT",rows));
    }
    public String export(UUID doctor,UUID branch,boolean upcoming) {
        return export(doctor,branch,upcoming?"UPCOMING":"HISTORY",null,null,null);
    }
    public String export(UUID doctor,UUID branch,String view,String scope,Instant from,Instant to) {
        StringBuilder out=new StringBuilder(template());
        if(!Set.of("CURRENT","PENDING","UPCOMING","HISTORY").contains(view)) throw new BusinessValidationException("FEE_EXPORT_VIEW_INVALID","Use CURRENT, PENDING, UPCOMING or HISTORY");
        if(view.equals("CURRENT") || view.equals("PENDING")) {
            for(int page=0;;page++) {
                var catalog=service.catalog(branch,null,view.equals("PENDING"),page,100);
                @SuppressWarnings("unchecked") var items=(List<Map<String,Object>>)catalog.get("items");
                for(var item:items) {
                    if(doctor!=null && !doctor.equals(item.get("doctorId"))) continue;
                    var fee=(DoctorConsultationPricing.Effective)item.get("effective");
                    if(view.equals("CURRENT") && fee==null) continue;
                    boolean central=fee!=null && fee.branchId()==null;
                    if(scope!=null && !scope.equals(central?"CENTRAL":"BRANCH_OVERRIDE")) continue;
                    out.append(String.join(",",List.of(cell(item.get("doctorId")),central?"CENTRAL":"BRANCH_OVERRIDE",
                        cell(central?null:item.get("branchId")),cell(fee==null?null:fee.newFee()),cell(fee==null?null:fee.followUpFee()),
                        cell(fee==null?null:fee.followUpValidityDays()),cell(fee==null?null:fee.effectiveFrom()),
                        cell(fee==null?null:fee.followUpEffectiveFrom()),cell(view.equals("PENDING")?"Pending fee setup":"Current effective fee"),
                        cell(fee==null?item.get("branchBaseVersionId"):fee.versionId())))).append("\r\n");
                }
                if(items.size()<100) break;
            }
            return out.toString();
        }
        for(int page=0;;page++) {
            var rows=service.history(doctor,branch,view.equals("UPCOMING"),page,100,scope,null,from,to);
            for(var r:rows) out.append(String.join(",",List.of(cell(r.get("service_id")),r.get("branch_id")==null?"CENTRAL":"BRANCH_OVERRIDE",
                cell(r.get("branch_id")),cell(r.get("price")),cell(r.get("follow_up_price")),
                cell(r.get("follow_up_validity_days")),cell(((java.sql.Timestamp)r.get("new_effective_from")).toInstant()),
                cell(((java.sql.Timestamp)r.get("follow_up_effective_from")).toInstant()),cell(r.get("change_reason")),
                cell(r.get("id"))))).append("\r\n");
            if(rows.size()<100) break;
        }
        return out.toString();
    }
    static String cell(Object value) {
        String text=value==null?"":value.toString();
        if(text.startsWith("=") || text.startsWith("+") || text.startsWith("-") || text.startsWith("@")) text="'"+text;
        return "\""+text.replace("\"","\"\"")+"\"";
    }
    static List<List<String>> parse(String input) {
        List<List<String>> rows=new ArrayList<>(); List<String> row=new ArrayList<>(); StringBuilder cell=new StringBuilder(); boolean quoted=false;
        for(int i=0;i<input.length();i++) {
            char c=input.charAt(i);
            if(c=='"') { if(quoted && i+1<input.length() && input.charAt(i+1)=='"') {cell.append('"');i++;} else quoted=!quoted; }
            else if(!quoted && (c==',' || c=='\n')) { row.add(cell.toString().trim());cell.setLength(0); if(c=='\n') { rows.add(row);row=new ArrayList<>();} }
            else if(c!='\r' || quoted) cell.append(c);
            if(rows.size()>501) throw new BusinessValidationException("FEE_IMPORT_TOO_LARGE","Maximum 500 data rows");
        }
        if(quoted) throw new BusinessValidationException("FEE_IMPORT_INVALID","Unterminated quoted CSV value");
        if(!row.isEmpty() || !cell.isEmpty()) {row.add(cell.toString().trim());rows.add(row);}
        return rows;
    }
}
