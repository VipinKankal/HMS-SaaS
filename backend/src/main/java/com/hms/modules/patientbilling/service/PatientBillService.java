package com.hms.modules.patientbilling.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.master.entity.ServiceMaster;
import com.hms.modules.master.repository.ServiceMasterRepository;
import com.hms.modules.opd.service.NumberingService;
import com.hms.modules.patientbilling.dto.request.PatientBillCreateRequest;
import com.hms.modules.patientbilling.dto.response.PatientBillResponse;
import com.hms.modules.patientbilling.entity.PatientBill;
import com.hms.modules.patientbilling.entity.PatientBillItem;
import com.hms.modules.patientbilling.entity.PatientCharge;
import com.hms.modules.patientbilling.entity.PatientDiscount;
import com.hms.modules.patientbilling.entity.PatientTaxRecord;
import com.hms.modules.patientbilling.mapper.PatientBillMapper;
import com.hms.modules.patientbilling.mapper.PatientBillItemMapper;
import com.hms.modules.patientbilling.policy.PatientBillStatusTransitionPolicy;
import com.hms.modules.patientbilling.repository.PatientChargeRepository;
import com.hms.modules.patientbilling.dto.response.PatientDiscountResponse;
import com.hms.modules.patientbilling.dto.response.PatientTaxRecordResponse;
import com.hms.modules.patientbilling.repository.PatientBillItemRepository;
import com.hms.modules.patientbilling.repository.PatientBillRepository;
import com.hms.modules.patientbilling.repository.PatientDiscountRepository;
import com.hms.modules.patientbilling.repository.PatientTaxRecordRepository;
import com.hms.modules.ipd.service.IpdBillPolicy;
import com.hms.modules.patient.repository.PatientRepository;

@Service
public class PatientBillService {
    private final JdbcTemplate radiologyJdbc;

    private static final String NOT_FOUND_CODE = "PATIENT_BILL_NOT_FOUND";
    private static final String CHARGE_NOT_FOUND_CODE = "PATIENT_CHARGE_NOT_FOUND";
    private static final String CHARGE_LIMIT_EXCEEDED_CODE = "PATIENT_CHARGE_LIMIT_EXCEEDED";
    private static final String CHARGE_INVALID_CODE = "PATIENT_CHARGE_INVALID_FOR_BILL";
    private static final String SERVICE_NOT_FOUND_CODE = "SERVICE_MASTER_NOT_FOUND";
    private static final String PERMISSION_VIEW = "PATIENT_BILL_VIEW";
    private static final String PERMISSION_CREATE = "PATIENT_BILL_CREATE";
    private static final String AUDIT_MODULE = "BILLING";
    private static final String AUDIT_ENTITY_TYPE = "PatientBill";
    private static final String SEQUENCE_TYPE = "PATIENT_BILL";
    private static final String BILL_PREFIX = "BL-";
    private static final String STATUS_DRAFT = "DRAFT";
    private static final String STATUS_ISSUED = "ISSUED";
    private static final String CHARGE_STATUS_ACTIVE = "ACTIVE";
    private static final String CHARGE_STATUS_BILLED = "BILLED";
    private static final String DISCOUNT_PERCENTAGE = "PERCENTAGE";
    private static final String DISCOUNT_FIXED = "FIXED";
    private static final int MONEY_SCALE = 4;

    private final PatientBillRepository repository;
    private final PatientBillItemRepository itemRepository;
    private final PatientDiscountRepository discountRepository;
    private final PatientTaxRecordRepository taxRecordRepository;
    private final PatientChargeRepository chargeRepository;
    private final PatientRepository patientRepository;
    private final ServiceMasterRepository serviceMasterRepository;
    private final PatientBillStatusTransitionPolicy transitionPolicy;
    private final NumberingService numberingService;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final IpdBillPolicy ipdPolicy;

    public PatientBillService(PatientBillRepository repository,
            PatientBillItemRepository itemRepository,
            PatientDiscountRepository discountRepository,
            PatientTaxRecordRepository taxRecordRepository,
            PatientChargeRepository chargeRepository,
            PatientRepository patientRepository,
            ServiceMasterRepository serviceMasterRepository,
            PatientBillStatusTransitionPolicy transitionPolicy,
            NumberingService numberingService,
            AuthorizationService authorizationService,
            AuditService auditService,
            JdbcTemplate radiologyJdbc,
            IpdBillPolicy ipdPolicy) {
        this.repository = repository;
        this.itemRepository = itemRepository;
        this.discountRepository = discountRepository;
        this.taxRecordRepository = taxRecordRepository;
        this.chargeRepository = chargeRepository;
        this.patientRepository = patientRepository;
        this.serviceMasterRepository = serviceMasterRepository;
        this.transitionPolicy = transitionPolicy;
        this.numberingService = numberingService;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.radiologyJdbc = radiologyJdbc;
        this.ipdPolicy = ipdPolicy;
    }

    @Transactional
    public PatientBillResponse create(PatientBillCreateRequest request) {
        authorizationService.requirePermission(PERMISSION_CREATE);
        return createValidated(request);
    }

    @Transactional
    public PatientBillResponse createIssuedForLaboratoryOrder(PatientBillCreateRequest request) {
        authorizationService.requireAnyPermission("LAB_ORDER_CREATE", PERMISSION_CREATE);
        return createIssuedForClinicalOrder(request, true);
    }

    @Transactional
    public PatientBillResponse createIssuedForRadiologyOrder(PatientBillCreateRequest request) {
        authorizationService.requireAnyPermission("RADIOLOGY_ORDER_CREATE", PERMISSION_CREATE);
        return createIssuedForClinicalOrder(request, false);
    }

    @Transactional(readOnly = true)
    public void validateClinicalOrderAssociation(UUID patientId, UUID opdVisitId, UUID admissionId) {
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();
        var patient = patientRepository.findByIdAndOrganizationIdAndBranchId(
                patientId, organizationId, branchId)
                .filter(row -> "ACTIVE".equals(row.getStatus()) && row.getDeceasedAt() == null)
                .orElseThrow(() -> new ResourceNotFoundException("PATIENT_NOT_FOUND", "Patient not found"));

        if (opdVisitId != null && !Boolean.TRUE.equals(radiologyJdbc.queryForObject("""
                select exists(select 1 from opd_visits
                              where id=? and organization_id=? and branch_id=? and patient_id=?
                                and status in ('REGISTERED','WAITING','IN_CONSULTATION'))
                """, Boolean.class, opdVisitId, organizationId, branchId, patient.getId()))) {
            throw new ResourceNotFoundException("OPD_VISIT_NOT_FOUND", "Eligible OPD visit not found");
        }
        if (admissionId != null && !Boolean.TRUE.equals(radiologyJdbc.queryForObject("""
                select exists(select 1 from admissions
                              where id=? and organization_id=? and branch_id=? and patient_id=?
                                and status='ADMITTED')
                """, Boolean.class, admissionId, organizationId, branchId, patient.getId()))) {
            throw new ResourceNotFoundException("ADMISSION_NOT_FOUND", "Active IPD admission not found");
        }
    }

    private PatientBillResponse createIssuedForClinicalOrder(
            PatientBillCreateRequest request, boolean laboratory) {
        List<PatientCharge> charges = authorizationService.hasRole("SUPER_ADMIN")
                ? chargeRepository.findByIdIn(request.chargeIds())
                : chargeRepository.findByIdInAndOrganizationIdAndBranchId(
                        request.chargeIds(), authorizationService.requireOrganizationId(),
                        authorizationService.requireBranchId());
        if (charges.size() != request.chargeIds().size()
                || charges.stream().anyMatch(charge -> laboratory
                        ? charge.getLaboratoryOrderItemId() == null || charge.getRadiologyOrderId() != null
                        : charge.getRadiologyOrderId() == null || charge.getLaboratoryOrderItemId() != null)) {
            throw new ConflictException(CHARGE_INVALID_CODE,
                    "Clinical order invoices can contain only charges from their own service");
        }

        java.util.Set<UUID> linkedBillIds = new java.util.LinkedHashSet<>();
        int linkedChargeCount = 0;
        for (UUID chargeId : request.chargeIds()) {
            List<UUID> billIds = radiologyJdbc.queryForList(
                    "select patient_bill_id from patient_bill_items where patient_charge_id=?",
                    UUID.class, chargeId);
            if (!billIds.isEmpty()) {
                linkedChargeCount++;
                linkedBillIds.addAll(billIds);
            }
        }
        if (linkedChargeCount > 0) {
            if (linkedChargeCount != request.chargeIds().size() || linkedBillIds.size() != 1) {
                throw new ConflictException(CHARGE_INVALID_CODE,
                        "Clinical order charges are linked to different invoices");
            }
            PatientBill bill = repository.findForUpdate(linkedBillIds.iterator().next())
                    .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Patient bill not found"));
            if (!request.patientId().equals(bill.getPatientId())
                    || !authorizationService.requireOrganizationId().equals(bill.getOrganizationId())
                    || !authorizationService.requireBranchId().equals(bill.getBranchId())) {
                throw new ConflictException(CHARGE_INVALID_CODE,
                        "Clinical order invoice does not match the current patient and branch");
            }
            if (STATUS_ISSUED.equals(bill.getStatus())) {
                return buildResponse(bill);
            }
            return issueValidated(bill.getId());
        }

        PatientBillResponse bill = createValidated(request);
        return issueValidated(bill.id());
    }

    private PatientBillResponse createValidated(PatientBillCreateRequest request) {
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();
        boolean superAdmin = authorizationService.hasRole("SUPER_ADMIN");
        if (request.admissionId() != null)
            ipdPolicy.lock(request);

        if (!superAdmin && patientRepository.findByIdAndOrganizationIdAndBranchId(
                request.patientId(), organizationId, branchId).isEmpty()) {
            throw new ResourceNotFoundException("PATIENT_NOT_FOUND", "Patient not found");
        }
        if (request.chargeIds().size() > PatientBillCreateRequest.MAX_CHARGE_IDS) {
            throw new BusinessValidationException(CHARGE_LIMIT_EXCEEDED_CODE,
                    "A bill cannot contain more than " + PatientBillCreateRequest.MAX_CHARGE_IDS + " charges");
        }
        if (radiologyJdbc != null) {
            request.chargeIds().stream().distinct().sorted().forEach(id -> radiologyJdbc.queryForList(
                    "select id from patient_charges where id=? and organization_id=? and radiology_order_id is not null for update",
                    id, organizationId));
        }
        List<PatientCharge> charges = superAdmin
                ? chargeRepository.findByIdIn(request.chargeIds())
                : chargeRepository.findByIdInAndOrganizationIdAndBranchId(
                        request.chargeIds(), organizationId, branchId);
        if (charges.size() != request.chargeIds().size()) {
            throw new ResourceNotFoundException(CHARGE_NOT_FOUND_CODE, "One or more patient charges were not found");
        }
        validateInvoiceSeparation(charges, request, organizationId, branchId);
        PatientBill bill = new PatientBill();
        bill.setOrganizationId(organizationId);
        bill.setBranchId(branchId);
        bill.setPatientId(request.patientId());
        bill.setStatus(STATUS_DRAFT);
        bill.setBillNumber(numberingService.next(SEQUENCE_TYPE, organizationId, branchId, BILL_PREFIX));
        bill.setPaidAmount(BigDecimal.ZERO);
        bill.setOutstandingAmount(BigDecimal.ZERO);
        Instant now = Instant.now();
        bill.setCreatedAt(now);
        bill.setUpdatedAt(now);

        List<PatientBillItem> items = new ArrayList<>();
        List<ServiceMaster> services = new ArrayList<>();
        BigDecimal grossTotal = BigDecimal.ZERO;
        for (PatientCharge charge : charges) {
            validateChargeForBill(charge, request);
            if (charge.getLaboratoryOrderItemId() != null) {
                if (!branchId.equals(charge.getBranchId()))
                    throw new BusinessValidationException("LAB_BRANCH_ACCESS_DENIED",
                            "Laboratory charge belongs to another branch");
                if (request.admissionId() == null && ((request.taxRate() != null && request.taxRate().signum() != 0)
                        || (request.discountPercentage() != null && request.discountPercentage().signum() != 0)
                        || (request.discountAmount() != null && request.discountAmount().signum() != 0)))
                    throw new BusinessValidationException("LAB_POLICY_REQUIRED",
                            "Laboratory discounts and tax application require an approved policy");
            }
            ServiceMaster service;
            if (charge.getRadiologyOrderId() != null) {
                if (!branchId.equals(charge.getBranchId()))
                    throw new BusinessValidationException("RADIOLOGY_BRANCH_DENIED",
                            "Imaging charges must belong to the billing branch");
                if (radiologyJdbc != null && !java.util.Objects.equals(charge.getRadiologyCurrencyCode(),
                        radiologyJdbc.queryForObject("select currency_code from organizations where id=?", String.class,
                                organizationId)))
                    throw new BusinessValidationException("RADIOLOGY_CURRENCY_CHANGED",
                            "Imaging snapshot currency differs from the current hospital currency; an approved conversion is required");
                if ((request.taxRate() != null && request.taxRate().signum() != 0)
                        || (request.discountPercentage() != null && request.discountPercentage().signum() != 0)
                        || (request.discountAmount() != null && request.discountAmount().signum() != 0))
                    throw new BusinessValidationException("RADIOLOGY_POLICY_REQUIRED",
                            "Imaging discount and tax application requires an approved policy");
                service = new ServiceMaster();
                service.setId(charge.getServiceId());
                service.setName(charge.getRadiologyProcedureName());
            } else {
                service = serviceMasterRepository.findById(charge.getServiceId()).orElseThrow(
                        () -> new ResourceNotFoundException(SERVICE_NOT_FOUND_CODE, "Service master not found"));
            }
            PatientBillItem item = new PatientBillItem();
            item.setPatientBillId(bill.getId());
            item.setPatientChargeId(charge.getId());
            item.setLaboratoryOrderItemId(charge.getLaboratoryOrderItemId());
            item.setServiceNameSnapshot(service.getName());
            item.setQuantity(charge.getQuantity());
            item.setUnitPrice(charge.getUnitPrice());
            item.setGrossAmount(charge.getGrossAmount());
            item.setDiscountAmount(BigDecimal.ZERO);
            item.setTaxableAmount(BigDecimal.ZERO);
            item.setTaxAmount(BigDecimal.ZERO);
            item.setTotalAmount(BigDecimal.ZERO);
            item.setCreatedAt(now);
            item.setUpdatedAt(now);
            items.add(item);
            services.add(service);
            grossTotal = grossTotal.add(charge.getGrossAmount());
        }

        BigDecimal totalDiscount = resolveDiscountAmount(request, grossTotal);
        boolean ipd = charges.stream().anyMatch(c -> c.getAdmissionId() != null);
        if (ipd)
            ipdPolicy.validate(charges, request, totalDiscount);
        if (totalDiscount.compareTo(grossTotal) > 0) {
            throw new ConflictException("PATIENT_BILL_DISCOUNT_EXCEEDS_GROSS",
                    "Discount cannot exceed the gross amount");
        }
        applyDiscount(items, totalDiscount, grossTotal);

        BigDecimal taxRate = request.taxRate() == null ? BigDecimal.ZERO : request.taxRate();
        BigDecimal totalTax = BigDecimal.ZERO;
        List<PatientTaxRecord> taxRecords = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            PatientBillItem item = items.get(i);
            ServiceMaster service = services.get(i);
            var ipdTax = ipd ? ipdPolicy.tax(charges.get(i)) : null;
            BigDecimal itemTaxRate = ipdTax == null ? taxRate : ipdTax.rate();
            BigDecimal taxable = item.getGrossAmount().subtract(item.getDiscountAmount());
            item.setTaxableAmount(taxable);
            BigDecimal tax = BigDecimal.ZERO;
            if (itemTaxRate.signum() > 0) {
                tax = taxable.multiply(itemTaxRate)
                        .divide(BigDecimal.valueOf(100), MONEY_SCALE, RoundingMode.HALF_UP);
            }
            item.setTaxAmount(tax);
            item.setTotalAmount(taxable.add(tax));
            totalTax = totalTax.add(tax);
            if (ipdTax != null
                    || (tax.signum() > 0 && Boolean.TRUE.equals(service.getTaxApplicable()) && taxRate.signum() > 0)) {
                PatientTaxRecord taxRecord = new PatientTaxRecord();
                taxRecord.setTaxName(
                        ipdTax == null ? (service.getTaxCode() == null ? "TAX" : service.getTaxCode()) : ipdTax.code());
                taxRecord.setTaxCode(ipdTax == null ? service.getTaxCode() : ipdTax.code());
                taxRecord.setRate(itemTaxRate);
                if (ipdTax != null)
                    taxRecord.setIpdTaxVersionId(ipdTax.id());
                taxRecord.setPatientBillItemId(item.getId());
                taxRecord.setTaxableAmount(taxable);
                taxRecord.setTaxAmount(tax);
                taxRecord.setCreatedAt(now);
                taxRecords.add(taxRecord);
            }
        }

        BigDecimal rawTotal = grossTotal.subtract(totalDiscount).add(totalTax);
        BigDecimal grandTotalRounded = rawTotal.setScale(0, RoundingMode.HALF_UP);
        BigDecimal roundOff = grandTotalRounded.subtract(rawTotal);

        bill.setGrossAmount(grossTotal);
        bill.setDiscountAmount(totalDiscount);
        bill.setTaxableAmount(grossTotal.subtract(totalDiscount));
        bill.setTaxAmount(totalTax);
        bill.setRoundOff(roundOff);
        bill.setGrandTotal(rawTotal.add(roundOff));
        bill.setOutstandingAmount(bill.getGrandTotal());

        PatientBill savedBill = repository.save(bill);
        for (PatientBillItem item : items) {
            item.setPatientBillId(savedBill.getId());
        }
        itemRepository.saveAll(items);
        if (!taxRecords.isEmpty()) {
            for (int i = 0; i < taxRecords.size(); i++) {
                taxRecords.get(i).setPatientBillId(savedBill.getId());
                taxRecords.get(i).setPatientBillItemId(items.get(i).getId());
            }
            taxRecordRepository.saveAll(taxRecords);
        }

        if (totalDiscount.signum() > 0) {
            PatientDiscount discount = new PatientDiscount();
            discount.setPatientBillId(savedBill.getId());
            discount.setDiscountType(resolveDiscountType(request));
            discount.setDescription(request.discountDescription());
            discount.setPercentage(request.discountPercentage());
            discount.setAmount(totalDiscount);
            discount.setApprovedBy(authorizationService.currentUserId());
            discount.setCreatedAt(now);
            discount.setUpdatedAt(now);
            discountRepository.save(discount);
        }

        for (PatientCharge charge : charges) {
            charge.setStatus(CHARGE_STATUS_BILLED);
            charge.setUpdatedAt(now);
        }
        chargeRepository.saveAll(charges);

        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "PATIENT_BILL_CREATE", AUDIT_ENTITY_TYPE, savedBill.getId())
                .withPatient(savedBill.getPatientId()));
        return buildResponse(savedBill);
    }

    @Transactional(readOnly = true)
    public PageResponse<PatientBillResponse> list(UUID patientId, String status, int page, int size) {
        authorizationService.requirePermission(PERMISSION_VIEW);
        UUID branchId = authorizationService.requireBranchId();
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<PatientBill> results = authorizationService.hasRole("SUPER_ADMIN")
                ? repository.search(patientId, status, branchId, pageRequest)
                : repository.searchForTenant(authorizationService.requireOrganizationId(),
                        patientId, status, branchId, pageRequest);
        return PageResponse.from(results, this::buildResponse);
    }

    @Transactional(readOnly = true)
    public PatientBillResponse get(UUID id) {
        authorizationService.requirePermission(PERMISSION_VIEW);
        PatientBill bill = requireScoped(id);
        return buildResponse(bill);
    }

    @Transactional
    public PatientBillResponse issue(UUID id) {
        authorizationService.requirePermission(PERMISSION_CREATE);
        return issueValidated(id);
    }

    private PatientBillResponse issueValidated(UUID id) {
        PatientBill bill = requireScoped(id);
        transitionPolicy.validate(bill.getStatus(), STATUS_ISSUED);
        bill.setStatus(STATUS_ISSUED);
        bill.setIssuedAt(Instant.now());
        bill.setUpdatedAt(Instant.now());
        PatientBill saved = repository.save(bill);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "PATIENT_BILL_ISSUE", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(saved.getPatientId()));
        return buildResponse(saved);
    }

    @Transactional
    public PatientBillResponse appendIpdCharges(UUID billId, UUID admissionId, List<UUID> chargeIds) {
        authorizationService.requirePermission(PERMISSION_CREATE);
        return appendIpdChargesValidated(billId, admissionId, chargeIds);
    }

    private PatientBillResponse appendIpdChargesValidated(UUID billId, UUID admissionId, List<UUID> chargeIds) {
        if (chargeIds == null || chargeIds.isEmpty()) {
            throw new BusinessValidationException("IPD_CHARGES_REQUIRED", "At least one accrued IPD charge is required");
        }

        requireScoped(billId);
        PatientBill bill = repository.findForUpdate(billId)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Patient bill not found"));
        if (!STATUS_ISSUED.equals(bill.getStatus())) {
            throw new ConflictException("IPD_BILL_NOT_ISSUED", "Accrued charges require the issued admission invoice");
        }
        if (!ipdPolicy.isIpdBill(billId)
                || !Boolean.TRUE.equals(radiologyJdbc.queryForObject("""
                        select exists(
                            select 1 from patient_bill_items i
                            join patient_charges c on c.id=i.patient_charge_id
                            where i.patient_bill_id=? and c.admission_id=?
                        )
                        """, Boolean.class, billId, admissionId))) {
            throw new ConflictException("IPD_BILL_ADMISSION_MISMATCH",
                    "Accrued charges must be appended to an invoice for the same admission");
        }

        List<UUID> distinctChargeIds = List.copyOf(new java.util.LinkedHashSet<>(chargeIds));
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();
        List<PatientCharge> charges = chargeRepository.findByIdInAndOrganizationIdAndBranchId(
                distinctChargeIds, organizationId, branchId);
        if (charges.size() != distinctChargeIds.size()) {
            throw new ResourceNotFoundException(CHARGE_NOT_FOUND_CODE, "One or more IPD charges were not found");
        }
        if (charges.stream().anyMatch(charge -> charge.getLaboratoryOrderItemId() != null
                || charge.getRadiologyOrderId() != null)) {
            throw new ConflictException(CHARGE_INVALID_CODE,
                    "Laboratory and Radiology charges must use their own invoices");
        }
        var request = new PatientBillCreateRequest(
                bill.getPatientId(), distinctChargeIds, null, admissionId, null, null, null, null, null);
        ipdPolicy.validate(charges, request, BigDecimal.ZERO);

        Instant now = Instant.now();
        BigDecimal addedGross = BigDecimal.ZERO;
        BigDecimal addedTax = BigDecimal.ZERO;
        List<PatientBillItem> items = new ArrayList<>();
        List<PatientTaxRecord> taxRecords = new ArrayList<>();
        for (PatientCharge charge : charges) {
            validateChargeForBill(charge, request);
            if (Boolean.TRUE.equals(radiologyJdbc.queryForObject(
                    "select exists(select 1 from patient_bill_items where patient_charge_id=?)",
                    Boolean.class, charge.getId()))) {
                throw new ConflictException(CHARGE_INVALID_CODE, "An IPD charge is already attached to an invoice");
            }

            ServiceMaster service;
            if (charge.getRadiologyOrderId() != null) {
                if (!branchId.equals(charge.getBranchId()))
                    throw new BusinessValidationException("RADIOLOGY_BRANCH_DENIED",
                            "Imaging charges must belong to the billing branch");
                if (radiologyJdbc != null && !java.util.Objects.equals(charge.getRadiologyCurrencyCode(),
                        radiologyJdbc.queryForObject("select currency_code from organizations where id=?",
                                String.class, organizationId))) {
                    throw new BusinessValidationException("RADIOLOGY_CURRENCY_CHANGED",
                            "Imaging snapshot currency differs from the current hospital currency; an approved conversion is required");
                }
                service = new ServiceMaster();
                service.setId(charge.getServiceId());
                service.setName(charge.getRadiologyProcedureName());
            } else {
                service = serviceMasterRepository.findById(charge.getServiceId())
                        .orElseThrow(() -> new ResourceNotFoundException(
                                SERVICE_NOT_FOUND_CODE, "Service master not found"));
                authorizationService.requireOrganizationMatch(service.getOrganizationId());
            }

            PatientBillItem item = new PatientBillItem();
            UUID itemId = UUID.randomUUID();
            item.setId(itemId);
            item.setPatientBillId(billId);
            item.setPatientChargeId(charge.getId());
            item.setServiceNameSnapshot(service.getName());
            item.setQuantity(charge.getQuantity());
            item.setUnitPrice(charge.getUnitPrice());
            item.setGrossAmount(charge.getGrossAmount());
            item.setDiscountAmount(BigDecimal.ZERO);
            item.setTaxableAmount(charge.getGrossAmount());
            item.setCreatedAt(now);
            item.setUpdatedAt(now);

            BigDecimal tax = BigDecimal.ZERO;
            IpdBillPolicy.TaxSnapshot ipdTax = ipdPolicy.tax(charge);
            if (ipdTax != null) {
                tax = item.getTaxableAmount().multiply(ipdTax.rate())
                        .divide(BigDecimal.valueOf(100), MONEY_SCALE, RoundingMode.HALF_UP);
                PatientTaxRecord taxRecord = new PatientTaxRecord();
                taxRecord.setPatientBillItemId(itemId);
                taxRecord.setIpdTaxVersionId(ipdTax.id());
                taxRecord.setTaxName(ipdTax.code());
                taxRecord.setTaxCode(ipdTax.code());
                taxRecord.setRate(ipdTax.rate());
                taxRecord.setTaxableAmount(item.getTaxableAmount());
                taxRecord.setTaxAmount(tax);
                taxRecord.setCreatedAt(now);
                taxRecords.add(taxRecord);
            }
            item.setTaxAmount(tax);
            item.setTotalAmount(item.getTaxableAmount().add(tax));
            items.add(item);
            addedGross = addedGross.add(charge.getGrossAmount());
            addedTax = addedTax.add(tax);
        }

        BigDecimal gross = zeroIfNull(bill.getGrossAmount()).add(addedGross);
        BigDecimal discount = zeroIfNull(bill.getDiscountAmount());
        BigDecimal taxable = gross.subtract(discount);
        BigDecimal tax = zeroIfNull(bill.getTaxAmount()).add(addedTax);
        BigDecimal rawTotal = taxable.add(tax);
        BigDecimal grandTotal = rawTotal.setScale(0, RoundingMode.HALF_UP);
        BigDecimal totalDelta = grandTotal.subtract(zeroIfNull(bill.getGrandTotal()));

        bill.setGrossAmount(gross);
        bill.setDiscountAmount(discount);
        bill.setTaxableAmount(taxable);
        bill.setTaxAmount(tax);
        bill.setRoundOff(grandTotal.subtract(rawTotal));
        bill.setGrandTotal(grandTotal);
        bill.setOutstandingAmount(zeroIfNull(bill.getOutstandingAmount()).add(totalDelta));
        bill.setUpdatedAt(now);
        PatientBill savedBill = repository.save(bill);

        for (PatientTaxRecord taxRecord : taxRecords) {
            taxRecord.setPatientBillId(billId);
        }
        itemRepository.saveAll(items);
        if (!taxRecords.isEmpty()) {
            taxRecordRepository.saveAll(taxRecords);
        }

        for (PatientCharge charge : charges) {
            charge.setStatus(CHARGE_STATUS_BILLED);
            charge.setUpdatedAt(now);
        }
        chargeRepository.saveAll(charges);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "PATIENT_BILL_APPEND_IPD_CHARGES", AUDIT_ENTITY_TYPE, savedBill.getId())
                .withPatient(savedBill.getPatientId()));
        return buildResponse(savedBill);
    }

    private static BigDecimal zeroIfNull(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private PatientBillResponse buildResponse(PatientBill bill) {
        return PatientBillMapper.toResponse(
                bill,
                itemRepository.findByPatientBillId(bill.getId()).stream().map(PatientBillItemMapper::toResponse)
                        .toList(),
                discountRepository.findByPatientBillId(bill.getId()).stream()
                        .map(d -> new PatientDiscountResponse(d.getId(), d.getPatientBillId(), d.getDiscountType(),
                                d.getDescription(), d.getPercentage(), d.getAmount(), d.getApprovedBy(),
                                d.getCreatedAt(), d.getUpdatedAt()))
                        .toList(),
                taxRecordRepository.findByPatientBillId(bill.getId()).stream()
                        .map(t -> new PatientTaxRecordResponse(t.getId(), t.getPatientBillId(),
                                t.getPatientBillItemId(),
                                t.getTaxName(), t.getTaxCode(), t.getRate(), t.getTaxableAmount(), t.getTaxAmount(),
                                t.getCreatedAt()))
                        .toList(),
                creditBalance(bill.getId()),
                departmentForBill(bill.getId()));
    }

    private String departmentForBill(UUID billId) {
        return radiologyJdbc.queryForObject("""
                select case when count(distinct department) > 1 then 'MIXED'
                           else coalesce(max(department), 'UNCLASSIFIED') end
                from (
                   select case
                       when c.laboratory_order_item_id is not null then 'LABORATORY'
                       when c.radiology_order_id is not null then 'RADIOLOGY'
                       when c.admission_id is not null then 'IPD'
                       when b.appointment_id is not null or c.opd_visit_id is not null then 'OPD'
                       else 'OPD'
                   end as department
                   from patient_bills b
                   left join patient_bill_items i on i.patient_bill_id=b.id
                   left join patient_charges c on c.id=i.patient_charge_id
                   where b.id=?
                ) classified
                """, String.class, billId);
    }

    private BigDecimal creditBalance(UUID billId) {
        return radiologyJdbc.queryForObject("""
                select greatest(
                    coalesce((select sum(p.amount) from patient_payments p
                              where p.patient_bill_id=b.id and p.status in ('SUCCESS','COMPLETED')),0)
                    - coalesce((select sum(r.amount) from patient_refunds r
                                where r.patient_bill_id=b.id and r.status='PROCESSED'),0)
                    - (coalesce(b.grand_total,0) - coalesce((
                        select sum(case when a.adjustment_type='CREDIT_NOTE' then a.amount
                                        when a.adjustment_type='DEBIT_NOTE' then -a.amount else 0 end)
                        from patient_adjustments a where a.patient_bill_id=b.id
                    ),0)), 0)
                from patient_bills b where b.id=?
                """, BigDecimal.class, billId);
    }

    private void validateChargeForBill(PatientCharge charge, PatientBillCreateRequest request) {
        authorizationService.requireOrganizationMatch(charge.getOrganizationId());
        if (!request.patientId().equals(charge.getPatientId())) {
            throw new ConflictException(CHARGE_INVALID_CODE,
                    "All charges must belong to the bill's patient");
        }
        if (!authorizationService.requireBranchId().equals(charge.getBranchId())) {
            throw new ConflictException(CHARGE_INVALID_CODE,
                    "All charges must belong to the billing branch");
        }
        if (!CHARGE_STATUS_ACTIVE.equals(charge.getStatus())) {
            throw new ConflictException(CHARGE_INVALID_CODE,
                    "Only active (unbilled) charges can be added to a bill");
        }
    }

    private void validateInvoiceSeparation(
            List<PatientCharge> charges,
            PatientBillCreateRequest request,
            UUID organizationId,
            UUID branchId) {
        java.util.Set<String> departments = new java.util.HashSet<>();
        for (PatientCharge charge : charges) {
            if (charge.getLaboratoryOrderItemId() != null && charge.getRadiologyOrderId() != null) {
                throw new ConflictException(CHARGE_INVALID_CODE,
                        "A charge cannot belong to both Laboratory and Radiology");
            }
            if (!java.util.Objects.equals(request.admissionId(), charge.getAdmissionId())
                    || !java.util.Objects.equals(request.opdVisitId(), charge.getOpdVisitId())) {
                throw new ConflictException(CHARGE_INVALID_CODE,
                        "Charge visit and admission must match the invoice relationship");
            }
            departments.add(charge.getLaboratoryOrderItemId() != null ? "LABORATORY"
                    : charge.getRadiologyOrderId() != null ? "RADIOLOGY"
                    : charge.getAdmissionId() != null ? "IPD" : "OPD");
        }
        if (departments.size() > 1) {
            throw new ConflictException(CHARGE_INVALID_CODE,
                    "IPD, Laboratory, Radiology and OPD charges must be billed separately");
        }
        if (request.opdVisitId() != null && !Boolean.TRUE.equals(radiologyJdbc.queryForObject("""
                select exists(select 1 from opd_visits
                              where id=? and organization_id=? and branch_id=? and patient_id=?)
                """, Boolean.class, request.opdVisitId(), organizationId, branchId, request.patientId()))) {
            throw new ResourceNotFoundException("OPD_VISIT_NOT_FOUND",
                    "OPD visit does not belong to this patient and billing branch");
        }
        if (request.admissionId() != null && !Boolean.TRUE.equals(radiologyJdbc.queryForObject("""
                select exists(select 1 from admissions
                              where id=? and organization_id=? and branch_id=? and patient_id=?)
                """, Boolean.class, request.admissionId(), organizationId, branchId, request.patientId()))) {
            throw new ResourceNotFoundException("ADMISSION_NOT_FOUND",
                    "IPD admission does not belong to this patient and billing branch");
        }
    }

    private static BigDecimal resolveDiscountAmount(PatientBillCreateRequest request, BigDecimal grossTotal) {
        if (DISCOUNT_PERCENTAGE.equals(request.discountType()) && request.discountPercentage() != null) {
            return grossTotal.multiply(request.discountPercentage())
                    .divide(BigDecimal.valueOf(100), MONEY_SCALE, RoundingMode.HALF_UP);
        }
        if (DISCOUNT_FIXED.equals(request.discountType()) && request.discountAmount() != null) {
            return request.discountAmount();
        }
        return BigDecimal.ZERO;
    }

    private static String resolveDiscountType(PatientBillCreateRequest request) {
        if (DISCOUNT_PERCENTAGE.equals(request.discountType())) {
            return DISCOUNT_PERCENTAGE;
        }
        if (DISCOUNT_FIXED.equals(request.discountType())) {
            return DISCOUNT_FIXED;
        }
        return null;
    }

    private static void applyDiscount(List<PatientBillItem> items, BigDecimal totalDiscount, BigDecimal grossTotal) {
        if (totalDiscount.signum() <= 0 || grossTotal.signum() <= 0) {
            return;
        }
        BigDecimal allocated = BigDecimal.ZERO;
        for (int i = 0; i < items.size(); i++) {
            PatientBillItem item = items.get(i);
            BigDecimal itemDiscount;
            if (i == items.size() - 1) {
                itemDiscount = totalDiscount.subtract(allocated);
            } else {
                itemDiscount = item.getGrossAmount().multiply(totalDiscount)
                        .divide(grossTotal, MONEY_SCALE, RoundingMode.HALF_UP);
                allocated = allocated.add(itemDiscount);
            }
            item.setDiscountAmount(itemDiscount);
        }
    }

    private PatientBill requireScoped(UUID id) {
        if (authorizationService.hasRole("SUPER_ADMIN")) {
            PatientBill bill = repository.findById(id)
                    .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Patient bill not found"));
            authorizationService.requireOrganizationMatch(bill.getOrganizationId());
            return bill;
        }
        UUID organizationId = authorizationService.requireOrganizationId();
        var bill = authorizationService.hasRole("HOSPITAL_OWNER")
                ? repository.findByIdAndOrganizationId(id, organizationId)
                : repository.findByIdAndOrganizationIdAndBranchId(
                        id, organizationId, authorizationService.requireBranchId());
        return bill
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Patient bill not found"));
    }
}
