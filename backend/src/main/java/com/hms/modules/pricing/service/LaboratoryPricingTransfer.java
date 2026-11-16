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
public class LaboratoryPricingTransfer {
    private final LaboratoryPricing pricing;
    private final AuthorizationService auth;
    public LaboratoryPricingTransfer(LaboratoryPricing pricing, AuthorizationService auth) { this.pricing=pricing; this.auth=auth; }
    public String template() {
        auth.requireRole("HOSPITAL_OWNER");
        return "Test ID,Branch ID,Price,MRP,Selling Price,Effective Date,Reason,Base Version ID\r\n";
    }
    public byte[] workbook(String csv) { auth.requireRole("HOSPITAL_OWNER"); return LaboratoryWorkbookReader.write(parse(csv)); }
    public LaboratoryPricing.Preview validate(MultipartFile file) throws java.io.IOException {
        auth.requireRole("HOSPITAL_OWNER");
        if(file.getSize()>2_000_000) throw new BusinessValidationException("LAB_IMPORT_TOO_LARGE","Maximum file size is 2 MB");
        String name=Objects.toString(file.getOriginalFilename(),"").toLowerCase(Locale.ROOT);
        if(!name.endsWith(".csv") && !name.endsWith(".xlsx"))
            throw new BusinessValidationException("LAB_IMPORT_FORMAT","Use a CSV or XLSX template");
        byte[] bytes;
        try(var in=file.getInputStream()) { bytes=in.readNBytes(2_000_001); }
        if(bytes.length>2_000_000) throw new BusinessValidationException("LAB_IMPORT_TOO_LARGE","Maximum file size is 2 MB");
        var parsed=name.endsWith(".xlsx")?LaboratoryWorkbookReader.read(bytes):parse(new String(bytes,StandardCharsets.UTF_8).replace("\uFEFF",""));
        if(parsed.isEmpty() || !String.join(",",parsed.getFirst()).equals(template().trim()))
            throw new BusinessValidationException("LAB_IMPORT_HEADERS","Use the downloaded template headers");
        if(parsed.size()>501) throw new BusinessValidationException("LAB_IMPORT_TOO_LARGE","Maximum 500 data rows");
        List<LaboratoryPricing.Row> rows=new ArrayList<>();
        List<LaboratoryPricing.Result> errors=new ArrayList<>();
        for(int i=1;i<parsed.size();i++) {
            var c=parsed.get(i);
            if(c.stream().allMatch(value -> value.isBlank())) continue;
            try {
                if(c.size()!=8) throw new IllegalArgumentException("Expected 8 columns");
                for(String value:c) if(value.stripLeading().matches("^[=+@].*"))
                    throw new IllegalArgumentException("Formula-like values are not accepted");
                rows.add(new LaboratoryPricing.Row(UUID.fromString(c.get(0)),c.get(1).isBlank()?null:UUID.fromString(c.get(1)),
                    new BigDecimal(c.get(2)),c.get(3).isBlank()?null:new BigDecimal(c.get(3)),
                    c.get(4).isBlank()?null:new BigDecimal(c.get(4)),Instant.parse(c.get(5)),c.get(6),
                    c.get(7).isBlank()?null:UUID.fromString(c.get(7))));
            } catch(RuntimeException ex) { errors.add(new LaboratoryPricing.Result(null,List.of("File row "+(i+1)+": "+ex.getMessage()),null,null,null)); }
        }
        if(!errors.isEmpty()) return new LaboratoryPricing.Preview(null,false,errors);
        return pricing.preview(rows);
    }
    public String export(UUID branch,String view) {
        auth.requireRole("HOSPITAL_OWNER");
        if(!Set.of("CURRENT","PENDING","UPCOMING","HISTORY").contains(view))
            throw new BusinessValidationException("LAB_EXPORT_VIEW","Use CURRENT, PENDING, UPCOMING or HISTORY");
        StringBuilder out=new StringBuilder(template());
        for(var test:pricing.catalog(branch,null)) {
            if(view.equals("CURRENT") || view.equals("PENDING")) {
                boolean pending=test.get("current_version_id")==null;
                if(view.equals("CURRENT") && pending || view.equals("PENDING") && !pending) continue;
                append(out,test.get("id"),branch,test.get("current_price"),null,null,null,"",test.get("latest_version_id"));
            } else for(var version:pricing.history((UUID)test.get("id"),branch)) {
                if(view.equals("UPCOMING") && !"SCHEDULED".equals(version.get("temporal_status"))) continue;
                Object at=version.get("effective_from");
                append(out,test.get("id"),branch,version.get("price"),version.get("mrp"),version.get("selling_price"),
                    at instanceof java.sql.Timestamp t?t.toInstant():at,version.get("change_reason"),version.get("id"));
            }
        }
        return out.toString();
    }
    private static void append(StringBuilder out,Object... values) {
        out.append(String.join(",",Arrays.stream(values).map(LaboratoryPricingTransfer::cell).toList())).append("\r\n");
    }
    static String cell(Object value) {
        String text=Objects.toString(value,"");
        if(text.stripLeading().matches("^[=+@\\-].*")) text="'"+text;
        return "\""+text.replace("\"","\"\"")+"\"";
    }
    static List<List<String>> parse(String input) {
        List<List<String>> rows=new ArrayList<>(); List<String> row=new ArrayList<>();
        StringBuilder cell=new StringBuilder(); boolean quoted=false;
        for(int i=0;i<input.length();i++) {
            char c=input.charAt(i);
            if(c=='"') { if(quoted && i+1<input.length() && input.charAt(i+1)=='"') { cell.append('"'); i++; } else quoted=!quoted; }
            else if(!quoted && (c==',' || c=='\n')) {
                row.add(cell.toString().trim()); cell.setLength(0);
                if(c=='\n') { rows.add(row); row=new ArrayList<>(); }
            } else if(c!='\r' || quoted) cell.append(c);
            if(rows.size()>501) throw new BusinessValidationException("LAB_IMPORT_TOO_LARGE","Maximum 500 data rows");
        }
        if(quoted) throw new BusinessValidationException("LAB_IMPORT_INVALID","Unterminated quoted value");
        if(!row.isEmpty() || !cell.isEmpty()) { row.add(cell.toString().trim()); rows.add(row); }
        return rows;
    }
}
