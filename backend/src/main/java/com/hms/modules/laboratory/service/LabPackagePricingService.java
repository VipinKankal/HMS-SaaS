package com.hms.modules.laboratory.service;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.laboratory.entity.LabPackage;
import com.hms.modules.laboratory.entity.LabPackageCompositionVersion;
import com.hms.modules.laboratory.repository.LabPackageCompositionVersionRepository;
import com.hms.modules.laboratory.repository.LabPackagePriceRepository;
import com.hms.modules.laboratory.repository.LabPackageRepository;
import com.hms.modules.laboratory.dto.response.LabPackagePriceResponse;
import com.hms.modules.laboratory.mapper.LabPackagePriceMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class LabPackagePricingService {

    private static final String NOT_FOUND = "LAB_PACKAGE_NOT_FOUND";
    private static final String AUDIT_MODULE = "LABORATORY";

    private final LabPackageRepository packageRepository;
    private final LabPackageCompositionVersionRepository versionRepository;
    private final LabPackagePriceRepository priceRepository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final LabPackagePriceMapper mapper;
    private final JdbcTemplate jdbc;

    public LabPackagePricingService(LabPackageRepository packageRepository,
            LabPackageCompositionVersionRepository versionRepository,
            LabPackagePriceRepository priceRepository,
            AuthorizationService authorizationService,
            AuditService auditService,
            LabPackagePriceMapper mapper,
            JdbcTemplate jdbc) {
        this.packageRepository = packageRepository;
        this.versionRepository = versionRepository;
        this.priceRepository = priceRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.mapper = mapper;
        this.jdbc = jdbc;
    }

    private UUID owner() {
        authorizationService.requireRole("HOSPITAL_OWNER");
        return authorizationService.requireOrganizationId();
    }

    @Transactional(readOnly = true)
    public List<LabPackagePriceResponse> catalog(UUID branch, String search) {
        UUID org = owner();
        String pattern = "%" + (search == null ? "" : search.toLowerCase()) + "%";
        return jdbc.query("""
            select p.id, p.package_id, p.composition_version_id, p.branch_id, p.package_price, p.mrp,
            p.hospital_selling_price, p.effective_from, p.reason, p.status, p.version_number, p.created_by, p.created_at,
            pkg.code as package_code, pkg.name as package_name, cv.version_number as composition_version
            from lab_package_prices p
            join lab_packages pkg on pkg.id = p.package_id and pkg.organization_id = p.organization_id
            join lab_package_composition_versions cv on cv.id = p.composition_version_id
            where p.organization_id = ?
            and (?::uuid is null or p.branch_id = ?::uuid)
            and (lower(pkg.code) like ? or lower(pkg.name) like ?)
            order by pkg.name, p.effective_from desc
            """, (rs, n) -> mapper.toResponse(rs), org, branch, branch, pattern, pattern)
            .stream().collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public LabPackagePriceResponse getPrice(UUID priceId) {
        UUID org = owner();
        return priceRepository.findById(priceId)
                .filter(p -> org.equals(p.getOrganizationId()))
                .map(mapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("LAB_PACKAGE_PRICE_NOT_FOUND", "Laboratory package price not found"));
    }

    @Transactional
    private LabPackagePriceResponse insertVersion(com.hms.modules.laboratory.dto.request.LabPackagePriceRequest request) {
        UUID org = owner();
        if (request.packageId() == null || request.compositionVersion() == null) {
            throw new BusinessValidationException("LAB_PACKAGE_PRICE_INVALID", "Package and composition version are required");
        }
        LabPackage pack = packageRepository.findById(request.packageId())
                .filter(p -> org.equals(p.getOrganizationId()))
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND, "Laboratory package not found"));
        LabPackageCompositionVersion version = versionRepository.findByPackageIdAndVersionNumber(pack.getId(), request.compositionVersion())
                .orElseThrow(() -> new ResourceNotFoundException("LAB_PACKAGE_COMPOSITION_NOT_FOUND", "Package composition version not found"));
        if (request.branchId() != null && !Integer.valueOf(1).equals(jdbc.queryForObject(
                "select count(*) from branches where id=? and organization_id=?", Integer.class, request.branchId(), org))) {
            throw new AuthorizationException("LAB_BRANCH_ACCESS_DENIED", "Branch is unavailable in your hospital");
        }
        if (request.packagePrice() == null || request.packagePrice().signum() < 0) {
            throw new BusinessValidationException("LAB_PACKAGE_PRICE_INVALID", "Package price is required and must be nonnegative");
        }
        if (request.mrp() != null && request.mrp().signum() < 0) {
            throw new BusinessValidationException("LAB_PACKAGE_PRICE_INVALID", "MRP must be nonnegative");
        }
        if (request.hospitalSellingPrice() != null && request.hospitalSellingPrice().signum() < 0) {
            throw new BusinessValidationException("LAB_PACKAGE_PRICE_INVALID", "Hospital selling price must be nonnegative");
        }
        if (request.effectiveFrom() == null) {
            throw new BusinessValidationException("LAB_PACKAGE_PRICE_INVALID", "Effective date is required");
        }
        if (request.reason() == null || request.reason().isBlank() || request.reason().length() > 500) {
            throw new BusinessValidationException("LAB_PACKAGE_PRICE_INVALID", "Reason is required (maximum 500 characters)");
        }
        Integer next = priceRepository.nextVersionNumber(org, request.packageId(), version.getId(), request.branchId());
        String status = request.effectiveFrom().isAfter(Instant.now()) ? "SCHEDULED" : "PUBLISHED";
        var price = new com.hms.modules.laboratory.entity.LabPackagePrice();
        price.setId(java.util.UUID.randomUUID());
        price.setOrganizationId(org);
        price.setPackageId(pack.getId());
        price.setCompositionVersionId(version.getId());
        price.setBranchId(request.branchId());
        price.setPackagePrice(request.packagePrice());
        price.setMrp(request.mrp());
        price.setHospitalSellingPrice(request.hospitalSellingPrice());
        price.setEffectiveFrom(request.effectiveFrom());
        price.setReason(request.reason());
        price.setStatus(status);
        price.setVersionNumber(next);
        price.setCreatedBy(authorizationService.currentUserId());
        var saved = priceRepository.saveAndFlush(price);
        auditService.record(AuditService.AuditEntry.of(AUDIT_MODULE, "LAB_PACKAGE_PRICE_PUBLISH", "LabPackagePrice", saved.getId()).withOrganization(org));
        return mapper.toResponse(saved);
    }

    public record Preview(UUID operationId, com.hms.modules.laboratory.dto.request.LabPackagePriceRequest change,
            BigDecimal oldPrice, BigDecimal newPrice, List<java.util.Map<String,Object>> includedTests) {}

    @Transactional
    public Preview preview(com.hms.modules.laboratory.dto.request.LabPackagePriceRequest request) {
        UUID org=owner();
        if(request==null || request.packageId()==null)throw new BusinessValidationException("LAB_PACKAGE_PRICE_INVALID","Package is required");
        lock(org,request.packageId());
        var version=validatePreview(org,request);
        UUID base=latest(org,request.packageId(),version.getId(),request.branchId());
        if(base!=null) {
            Instant previous=jdbc.queryForObject("select effective_from from lab_package_prices where id=?",java.sql.Timestamp.class,base).toInstant();
            if(!request.effectiveFrom().isAfter(previous)) throw new BusinessValidationException("LAB_PACKAGE_DATE_INVALID","Effective date must follow the latest scope version");
        }
        var effective=effective(org,request.packageId(),version.getId(),request.branchId());
        BigDecimal current=effective==null?null:effective.rate();
        UUID id=UUID.randomUUID();
        jdbc.update("""
            insert into laboratory_package_price_operations(id,organization_id,actor_id,package_id,composition_version_id,
            branch_id,package_price,mrp,selling_price,effective_from,reason,base_version_id,effective_base_version_id) values(?,?,?,?,?,?,?,?,?,?,?,?,?)
            """,id,org,authorizationService.currentUserId(),request.packageId(),version.getId(),request.branchId(),
            request.packagePrice(),request.mrp(),request.hospitalSellingPrice(),java.sql.Timestamp.from(request.effectiveFrom()),request.reason(),base,effective==null?null:effective.id());
        return new Preview(id,request,current,request.hospitalSellingPrice()==null?request.packagePrice():request.hospitalSellingPrice(),
            jdbc.queryForList("select test_id,test_code_snapshot,test_name_snapshot from lab_package_composition_items where composition_version_id=? order by test_code_snapshot",version.getId()));
    }
    private record EffectiveBase(UUID id,BigDecimal rate) {}
    private EffectiveBase effective(UUID org,UUID pack,UUID composition,UUID branch) {
        return jdbc.query("""
            select id,coalesce(hospital_selling_price,package_price) from lab_package_prices
            where organization_id=? and package_id=? and composition_version_id=?
              and (branch_id=? or branch_id is null) and effective_from<=now()
            order by case when branch_id is null then 1 else 0 end,effective_from desc limit 1
            """,(rs,n)->new EffectiveBase(rs.getObject(1,UUID.class),rs.getBigDecimal(2)),org,pack,composition,branch).stream().findFirst().orElse(null);
    }

    @Transactional
    public LabPackagePriceResponse publishPreview(UUID id) {
        UUID org=owner();
        var operations=jdbc.queryForList("select * from laboratory_package_price_operations where id=? and organization_id=? and actor_id=? for update",id,org,authorizationService.currentUserId());
        if(operations.isEmpty())throw new ResourceNotFoundException("LAB_PACKAGE_PREVIEW_NOT_FOUND","Package preview not found");
        var op=operations.getFirst();
        if(op.get("published_version_id")!=null)return getPrice((UUID)op.get("published_version_id"));
        if(((java.sql.Timestamp)op.get("created_at")).toInstant().isBefore(Instant.now().minusSeconds(1800)))
            throw new BusinessValidationException("LAB_PACKAGE_PREVIEW_EXPIRED","Package preview expired; preview again");
        UUID pack=(UUID)op.get("package_id"),composition=(UUID)op.get("composition_version_id"),branch=(UUID)op.get("branch_id");
        lock(org,pack);
        var version=versionRepository.findById(composition).orElseThrow(()->new ResourceNotFoundException("LAB_PACKAGE_COMPOSITION_NOT_FOUND","Composition not found"));
        var request=new com.hms.modules.laboratory.dto.request.LabPackagePriceRequest(pack,version.getVersionNumber(),branch,
            (BigDecimal)op.get("package_price"),(BigDecimal)op.get("mrp"),(BigDecimal)op.get("selling_price"),
            ((java.sql.Timestamp)op.get("effective_from")).toInstant(),(String)op.get("reason"));
        validatePreview(org,request);
        if(!java.util.Objects.equals(op.get("base_version_id"),latest(org,pack,composition,branch)))
            throw new BusinessValidationException("LAB_PACKAGE_PREVIEW_STALE","Package price changed; preview again");
        var effective=effective(org,pack,composition,branch);
        if(!java.util.Objects.equals(op.get("effective_base_version_id"),effective==null?null:effective.id()))
            throw new BusinessValidationException("LAB_PACKAGE_PREVIEW_STALE","Effective package price changed; preview again");
        var result=insertVersion(request);
        jdbc.update("update laboratory_package_price_operations set published_version_id=? where id=?",result.id(),id);
        return result;
    }

    private LabPackageCompositionVersion validatePreview(UUID org,com.hms.modules.laboratory.dto.request.LabPackagePriceRequest r) {
        if(r==null || r.packageId()==null || r.compositionVersion()==null)
            throw new BusinessValidationException("LAB_PACKAGE_PRICE_INVALID","Package and composition are required");
        var pack=packageRepository.findById(r.packageId()).filter(p->org.equals(p.getOrganizationId()))
            .orElseThrow(()->new ResourceNotFoundException(NOT_FOUND,"Package not found"));
        if(!"ACTIVE".equals(pack.getCatalogStatus()) || !java.util.Objects.equals(pack.getCurrentCompositionVersion(),r.compositionVersion()))
            throw new BusinessValidationException("LAB_PACKAGE_COMPOSITION_CHANGED","Use the active current package composition");
        if(r.branchId()!=null && !Integer.valueOf(1).equals(jdbc.queryForObject("select count(*) from branches where id=? and organization_id=?",Integer.class,r.branchId(),org)))
            throw new AuthorizationException("LAB_BRANCH_ACCESS_DENIED","Branch unavailable in your hospital");
        for(BigDecimal amount:new BigDecimal[]{r.packagePrice(),r.mrp(),r.hospitalSellingPrice()})
            if(amount!=null && (amount.signum()<0 || amount.stripTrailingZeros().scale()>4 || amount.precision()-amount.scale()>15))
                throw new BusinessValidationException("LAB_PACKAGE_PRICE_INVALID","Amounts must be nonnegative with at most four decimals");
        if(r.packagePrice()==null || r.effectiveFrom()==null || r.reason()==null || r.reason().isBlank() || r.reason().length()>500)
            throw new BusinessValidationException("LAB_PACKAGE_PRICE_INVALID","Price, effective date and reason are required");
        var version=versionRepository.findByPackageIdAndVersionNumber(r.packageId(),r.compositionVersion())
            .orElseThrow(()->new ResourceNotFoundException("LAB_PACKAGE_COMPOSITION_NOT_FOUND","Composition not found"));
        Integer total=jdbc.queryForObject("select count(*) from lab_package_composition_items where composition_version_id=?",Integer.class,version.getId());
        Integer invalid=jdbc.queryForObject("""
            select count(*) from lab_package_composition_items i left join lab_test_masters t on t.id=i.test_id
            where i.composition_version_id=? and (t.id is null or t.organization_id is distinct from ?::uuid or t.status is distinct from 'ACTIVE')
            """,Integer.class,version.getId(),org);
        if(total==0 || invalid>0)throw new BusinessValidationException("LAB_PACKAGE_TEST_INVALID","Package must contain authorized active tests");
        return version;
    }
    private void lock(UUID org,UUID pack) {
        jdbc.queryForObject("select pg_advisory_xact_lock(hashtextextended(?,0))",Object.class,"lab-package-price:"+org+":"+pack);
        jdbc.queryForList("select id from lab_packages where id=? and organization_id=? for update",pack,org);
    }
    private UUID latest(UUID org,UUID pack,UUID composition,UUID branch) {
        return jdbc.query("select id from lab_package_prices where organization_id=? and package_id=? and composition_version_id=? and branch_id is not distinct from ?::uuid order by effective_from desc,created_at desc limit 1",
            (rs,n)->rs.getObject(1,UUID.class),org,pack,composition,branch).stream().findFirst().orElse(null);
    }
    @Transactional(readOnly=true)
    public List<java.util.Map<String,Object>> definitions(UUID branch,String search) {
        UUID org=owner();
        if(branch!=null && !Integer.valueOf(1).equals(jdbc.queryForObject("select count(*) from branches where id=? and organization_id=?",Integer.class,branch,org)))
            throw new AuthorizationException("LAB_BRANCH_ACCESS_DENIED","Branch unavailable in your hospital");
        String pattern="%"+(search==null?"":search.toLowerCase(java.util.Locale.ROOT))+"%";
        return jdbc.queryForList("""
            select p.id,p.code,p.name,p.current_composition_version,p.catalog_status,v.id as latest_version_id,
              coalesce(v.hospital_selling_price,v.package_price) as latest_price,v.effective_from,
              coalesce(c.hospital_selling_price,c.package_price) as current_price
            from lab_packages p join lab_package_composition_versions cv on cv.package_id=p.id and cv.version_number=p.current_composition_version
            left join lateral (select * from lab_package_prices pp where pp.organization_id=p.organization_id
              and pp.package_id=p.id and pp.composition_version_id=cv.id and pp.branch_id is not distinct from ?::uuid
              order by pp.effective_from desc,pp.created_at desc limit 1) v on true
            left join lateral (select * from lab_package_prices pp where pp.organization_id=p.organization_id
              and pp.package_id=p.id and pp.composition_version_id=cv.id and (pp.branch_id=? or pp.branch_id is null)
              and pp.effective_from<=now() order by case when pp.branch_id is null then 1 else 0 end,pp.effective_from desc limit 1) c on true
            where p.organization_id=? and (lower(p.name) like ? or lower(p.code) like ?) order by p.name
            """,branch,branch,org,pattern,pattern);
    }

    @Transactional(readOnly = true)
    public List<LabPackagePriceResponse> history(UUID packageId, Integer compositionVersion, UUID branch) {
        UUID org = owner();
        return priceRepository.findByPackageAndComposition(org, packageId, compositionVersion, branch).stream()
                .map(mapper::toResponse).collect(Collectors.toList());
    }

    public BigDecimal applicableRate(com.hms.modules.laboratory.dto.response.LabPackagePriceResponse price) {
        if (price == null) return null;
        return price.hospitalSellingPrice() != null ? price.hospitalSellingPrice() : price.packagePrice();
    }
}
