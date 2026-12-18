package com.hms.modules.ipd.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.ipd.policy.AdmissionStateTransitionPolicy;
import com.hms.modules.ipd.dto.request.AdmissionRequest;
import com.hms.modules.ipd.dto.request.BedAssignmentRequest;
import com.hms.modules.ipd.dto.response.AdmissionResponse;
import com.hms.modules.ipd.entity.Admission;
import com.hms.modules.ipd.enums.AdmissionType;
import com.hms.modules.ipd.enums.LegacyAdmissionTypeCode;
import com.hms.modules.ipd.mapper.AdmissionMapper;
import com.hms.modules.ipd.repository.AdmissionRepository;
import com.hms.modules.ipd.repository.AdmissionTypeRepository;
import com.hms.modules.doctor.repository.DoctorProfileRepository;
import com.hms.modules.opd.service.NumberingService;
import com.hms.modules.patient.entity.Patient;
import com.hms.modules.patient.repository.PatientRepository;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.repository.UserRepository;
@Service
public class AdmissionService {

    private static final String NOT_FOUND_CODE = "ADMISSION_NOT_FOUND";
    private static final String ADMISSION_TYPE_NOT_FOUND_CODE = "ADMISSION_TYPE_NOT_FOUND";
    private static final String DEFAULT_STATUS = "ADMITTED";
    private static final String DISCHARGED_STATUS = "DISCHARGED";
    private static final String CANCELLED_STATUS = "CANCELLED";
    private static final Set<String> ACTIVE_STATUSES = Set.of("ADMITTED", "ON_HOLD");
    private static final Set<String> CLOSING_STATUSES = Set.of(DISCHARGED_STATUS, CANCELLED_STATUS);
    private static final String SEQUENCE_TYPE = "ADMISSION";
    private static final String NUMBER_PREFIX = "ADM-";
    private static final String AUDIT_MODULE = "IPD";
    private static final String AUDIT_ENTITY_TYPE = "Admission";

    private final AdmissionRepository repository;
    private final AdmissionTypeRepository admissionTypeRepository;
    private final PatientRepository patientRepository;
    private final DoctorProfileRepository doctorProfileRepository;
    private final BedAssignmentService bedAssignmentService;
    private final AdmissionStateTransitionPolicy transitionPolicy;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final NumberingService numberingService;
    private final IpdTariffSnapshots tariffSnapshots;
    private final UserRepository userRepository;

    public AdmissionService(AdmissionRepository repository,
                            AdmissionTypeRepository admissionTypeRepository,
                            PatientRepository patientRepository,
                            DoctorProfileRepository doctorProfileRepository,
                            BedAssignmentService bedAssignmentService,
                            AdmissionStateTransitionPolicy transitionPolicy,
                            AuthorizationService authorizationService,
                            AuditService auditService,
                            NumberingService numberingService, IpdTariffSnapshots tariffSnapshots,
                            UserRepository userRepository) {
        this.repository = repository;
        this.admissionTypeRepository = admissionTypeRepository;
        this.patientRepository = patientRepository;
        this.doctorProfileRepository = doctorProfileRepository;
        this.bedAssignmentService = bedAssignmentService;
        this.transitionPolicy = transitionPolicy;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.numberingService = numberingService;
        this.tariffSnapshots = tariffSnapshots;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<AdmissionResponse> list(UUID patientId, UUID doctorId, String status, int page, int size) {
        String statusFilter = status == null || status.isBlank() ? null : status;
        requireListViewAccess(statusFilter);
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.hasRole("HOSPITAL_OWNER")
                ? null
                : authorizationService.requireBranchId();
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, "admittedAt"));
        Page<Admission> results = repository.searchForTenant(
                organizationId, branchId, patientId, doctorId, statusFilter, pageable);
        Map<UUID, com.hms.modules.ipd.entity.AdmissionType> legacyTypes =
                legacyTypesFor(results.getContent(), organizationId);
        Map<UUID, BillingSummary> billingSummaries = billingSummaries(
                results.getContent().stream()
                        .filter(Objects::nonNull)
                        .map(admission -> admission.getId())
                        .toList());
        return PageResponse.from(results, admission -> {
            BillingSummary summary = billingSummaries.get(admission.getId());
            IpdBillingService.AdmissionBillingResult billing = summary == null
                    ? null : summary.toBillingResult();
            return AdmissionMapper.toResponse(admission, admission.getAdmissionTypeId() == null
                    ? null : legacyTypes.get(admission.getAdmissionTypeId()),
                    summary == null ? null : summary.outstandingAmount(), billing);
        });
    }

    @Transactional(readOnly = true)
    public AdmissionResponse get(UUID id) {
        requireViewAccess();
        return toResponse(require(id));
    }

    private Instant resolveAdmissionTime(AdmissionRequest request) {
        if (request.admissionDate() == null || request.admissionTime() == null) {
            return Instant.now();
        }
        try {
            return LocalDateTime.of(request.admissionDate(), request.admissionTime())
                    .atZone(ZoneId.of("Asia/Kolkata"))
                    .toInstant();
        } catch (DateTimeParseException requestError) {
            throw new BusinessValidationException("INVALID_ADMISSION_DATE_TIME",
                    "The admission date and time are invalid.");
        }
    }

    @Transactional
    public AdmissionResponse create(AdmissionRequest request) {
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();
        authorizationService.requireAnyRole("HOSPITAL_ADMIN", "HOSPITAL_OWNER", "RECEPTIONIST");
        authorizationService.requirePermission("IPD_ADMISSION_CREATE");
        authorizationService.requirePermission("PATIENT_BILL_CREATE");
        String requestedPaymentChoice = request.paymentChoice() == null || request.paymentChoice().isBlank()
                ? "PAY_LATER" : request.paymentChoice().trim().toUpperCase(java.util.Locale.ROOT);
        if ("PAY_NOW".equals(requestedPaymentChoice)) {
            authorizationService.requirePermission("PATIENT_PAYMENT_CREATE");
        } else if (!"PAY_LATER".equals(requestedPaymentChoice)) {
            throw new BusinessValidationException("INVALID_PAYMENT_CHOICE",
                    "Choose Pay Now or Pay Later for the admission bill");
        }
        if ("PAY_LATER".equals(requestedPaymentChoice)
                && (request.paymentMethodId() != null || request.amountReceived() != null)) {
            throw new BusinessValidationException("ADMISSION_PAYMENT_FIELDS_NOT_ALLOWED",
                    "Payment method and amount are only accepted for Pay Now");
        }
        if ("PAY_NOW".equals(requestedPaymentChoice)) {
            if (request.paymentMethodId() == null) {
                throw new BusinessValidationException("PAYMENT_METHOD_REQUIRED",
                        "A payment method is required for Pay Now");
            }
            if (request.amountReceived() == null || request.amountReceived().signum() <= 0) {
                throw new BusinessValidationException("INVALID_PAYMENT_AMOUNT",
                        "A valid amount received is required for Pay Now");
            }
        }
        if (request.patientId() == null) {
            throw new BusinessValidationException("PATIENT_ID_REQUIRED", "The patientId is required");
        }
        if (authorizationService.hasRole("RECEPTIONIST") && request.bedId() == null) {
            throw new BusinessValidationException("BED_ID_REQUIRED",
                    "Receptionist admissions require an available, price-ready bed.");
        }
        String admissionTypeCode = resolveNewAdmissionType(request, organizationId);
        Patient patient = patientRepository.findForAdmissionByIdAndOrganizationId(
                request.patientId(), organizationId).orElseThrow(() ->
                new ResourceNotFoundException("PATIENT_NOT_FOUND", "Patient not found"));
        validatePatientForAdmission(patient, organizationId, branchId);
        if (repository.existsByOrganizationIdAndPatientIdAndStatusIn(
                organizationId, request.patientId(), ACTIVE_STATUSES)) {
            throw new ConflictException("ACTIVE_ADMISSION_EXISTS",
                    "Patient already has an active IPD admission.");
        }
        validateAdmittingDoctor(request.admittingDoctorId(), organizationId, branchId);
        validateAdmittingDoctor(request.attendingDoctorId(), organizationId, branchId);
        var actor = authorizationService.currentUser();
        User staff = userRepository.findByIdAndOrganizationId(actor.userId(), organizationId)
                .orElseThrow(() -> new AuthorizationException(
                        "AUTHENTICATED_STAFF_NOT_FOUND", "Authenticated staff record is unavailable"));
        Admission entity = new Admission();
        AdmissionMapper.apply(entity, request);
        entity.setAdmissionTypeCode(admissionTypeCode);
        entity.setOrganizationId(organizationId);
        entity.setBranchId(branchId);
        entity.setPatientId(request.patientId());
        entity.setCreatedBy(actor.userId());
        entity.setCreatedByName(java.util.stream.Stream.of(
                        staff.getFirstName(), staff.getMiddleName(), staff.getLastName())
                .filter(part -> part != null && !part.isBlank())
                .collect(java.util.stream.Collectors.joining(" ")));
        entity.setCreatedByRole(String.join(", ", actor.roles().stream().sorted().toList()));
        String number = numberingService.next(SEQUENCE_TYPE, organizationId, branchId, NUMBER_PREFIX);
        entity.setAdmissionNumber(number);
        Instant now = Instant.now();
        Instant admittedAt = resolveAdmissionTime(request);
        entity.setStatus(DEFAULT_STATUS);
        entity.setAdmittedAt(admittedAt);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        Admission saved = repository.save(entity);
        repository.flush();
        IpdBillingService.AdmissionBillingResult billing = tariffSnapshots.admission(saved, request);
        if (request.bedId() != null) {
            bedAssignmentService.assignBedAt(saved.getId(),
                    new BedAssignmentRequest(request.bedId(), "INITIAL_ADMISSION"), admittedAt);
        }
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "ADMISSION_CREATE", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(saved.getPatientId()));
        return toResponse(saved, billing);
    }

    @Transactional
    public AdmissionResponse update(UUID id, AdmissionRequest request) {
        Admission entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        authorizationService.requirePermission("IPD_ADMISSION_UPDATE");
        if (CLOSING_STATUSES.contains(entity.getStatus())) {
            throw new ConflictException("INVALID_ADMISSION_STATE",
                    "A closed admission cannot be updated");
        }
        String admissionTypeCode = resolveUpdatedAdmissionTypeCode(request, entity.getOrganizationId());
        validateAdmittingDoctor(request.admittingDoctorId(), entity.getOrganizationId(), entity.getBranchId());
        validateAdmittingDoctor(request.attendingDoctorId(), entity.getOrganizationId(), entity.getBranchId());
        if (ACTIVE_STATUSES.contains(entity.getStatus())
                && !Objects.equals(entity.getPatientId(), request.patientId())) {
            Patient patient = patientRepository.findForAdmissionByIdAndOrganizationId(
                    request.patientId(), entity.getOrganizationId()).orElseThrow(() ->
                    new ResourceNotFoundException("PATIENT_NOT_FOUND", "Patient not found"));
            validatePatientForAdmission(patient, entity.getOrganizationId(), entity.getBranchId());
            if (repository.existsByOrganizationIdAndPatientIdAndStatusInAndIdNot(
                    entity.getOrganizationId(), request.patientId(), ACTIVE_STATUSES, entity.getId())) {
                throw new ConflictException("ACTIVE_ADMISSION_EXISTS",
                        "Patient already has an active IPD admission.");
            }
        } else {
            validatePatient(request.patientId(), entity.getOrganizationId(), entity.getBranchId());
        }
        AdmissionMapper.apply(entity, request);
        entity.setAdmissionTypeCode(admissionTypeCode);
        if (request.admissionDate() != null || request.admissionTime() != null) {
            if (request.admissionDate() == null || request.admissionTime() == null) {
                throw new BusinessValidationException("INVALID_ADMISSION_DATE_TIME",
                        "Admission date and time must be provided together.");
            }
            entity.setAdmittedAt(resolveAdmissionTime(request));
        }
        entity.setUpdatedAt(Instant.now());
        Admission saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "ADMISSION_UPDATE", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(saved.getPatientId()));
        return toResponse(saved);
    }

    @Transactional
    public AdmissionResponse changeStatus(UUID id, String requestedStatus) {
        Admission entity = require(id);
        if (DISCHARGED_STATUS.equals(requestedStatus)) {
            authorizationService.requirePermission("IPD_DISCHARGE");
            throw new ConflictException("DISCHARGE_WORKFLOW_REQUIRED",
                    "Use the discharge workflow to close an admission");
        }
        authorizationService.requirePermission("IPD_ADMISSION_UPDATE");
        transitionPolicy.validate(entity.getStatus(), requestedStatus);
        Instant now = Instant.now();
        entity.setStatus(requestedStatus);
        if (CLOSING_STATUSES.contains(requestedStatus)) {
            bedAssignmentService.releaseActiveBedAt(id, "ADMISSION_" + requestedStatus, now);
        }
        entity.setUpdatedAt(now);
        Admission saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "ADMISSION_STATUS_CHANGE", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(saved.getPatientId()));
        return toResponse(saved);
    }

    private String resolveNewAdmissionType(AdmissionRequest request, UUID organizationId) {
        if (request.admissionTypeId() != null && request.admissionTypeCode() != null) {
            throw new BusinessValidationException("ADMISSION_TYPE_AMBIGUOUS",
                    "Provide either a legacy admission type ID or an approved admission type code, not both.");
        }
        if (request.admissionTypeId() != null) {
            throw new BusinessValidationException("LEGACY_ADMISSION_TYPE_NOT_ALLOWED",
                    "Legacy admission type IDs are no longer accepted. Use an approved admission type code.");
        }
        if (request.admissionTypeCode() == null || request.admissionTypeCode().isBlank()) {
            throw new BusinessValidationException("ADMISSION_TYPE_REQUIRED",
                    "An approved admission type is required.");
        }
        return AdmissionType.fromCode(request.admissionTypeCode())
            .map(admissionType -> admissionType.name())
                .orElseThrow(() -> new BusinessValidationException(
                        "ADMISSION_TYPE_INVALID", "The admission type code is not approved."));
    }

    private String resolveUpdatedAdmissionTypeCode(AdmissionRequest request, UUID organizationId) {
        com.hms.modules.ipd.entity.AdmissionType legacyType = null;
        if (request.admissionTypeId() != null) {
            legacyType = admissionTypeRepository.findByIdAndOrganizationId(
                    request.admissionTypeId(), organizationId)
                    .filter(type -> "ACTIVE".equals(type.getStatus()))
                    .orElseThrow(() -> new ResourceNotFoundException(
                            ADMISSION_TYPE_NOT_FOUND_CODE, "Admission type not found"));
        }

        String requestedCode = normalizeAdmissionTypeCode(request.admissionTypeCode());
        boolean approvedCode = AdmissionType.fromCode(requestedCode).isPresent();
        boolean legacyCode = LegacyAdmissionTypeCode.fromCode(requestedCode).isPresent();
        if (requestedCode != null && !approvedCode && !legacyCode) {
            throw new BusinessValidationException("ADMISSION_TYPE_INVALID",
                    "The admission type code is not recognized.");
        }
        String masterCode = legacyType == null ? null : normalizeAdmissionTypeCode(legacyType.getCode());
        if (requestedCode != null && masterCode != null && !requestedCode.equals(masterCode)) {
            throw new BusinessValidationException("ADMISSION_TYPE_MISMATCH",
                    "The enum admission type does not match the selected legacy admission type.");
        }
        if (requestedCode != null) return requestedCode;
        if (masterCode != null && (AdmissionType.fromCode(masterCode).isPresent()
                || LegacyAdmissionTypeCode.fromCode(masterCode).isPresent())) {
            return masterCode;
        }
        return null;
    }

    private static String normalizeAdmissionTypeCode(String code) {
        return code == null || code.isBlank() ? null : code.trim().toUpperCase(java.util.Locale.ROOT);
    }

    private AdmissionResponse toResponse(Admission admission) {
        return toResponse(admission, null);
    }

    private AdmissionResponse toResponse(Admission admission, IpdBillingService.AdmissionBillingResult billing) {
        com.hms.modules.ipd.entity.AdmissionType legacyType = admission.getAdmissionTypeId() == null
                ? null
                : admissionTypeRepository.findByIdAndOrganizationId(
                        admission.getAdmissionTypeId(), admission.getOrganizationId()).orElse(null);
        IpdBillingService.AdmissionBillingResult visibleBilling = billing == null
                ? null
                : authorizationService.hasPermission("PATIENT_BILL_VIEW")
                        ? billing
                        : new IpdBillingService.AdmissionBillingResult(
                                billing.billingStatus(), null, null, null, null, null, null, null, null,
                                billing.financialReviewRequired());
        BillingSummary summary = authorizationService.hasPermission("PATIENT_BILL_VIEW")
                ? billingSummaries(List.of(admission.getId())).get(admission.getId())
                : null;
        if (visibleBilling == null && summary != null) {
            visibleBilling = summary.toBillingResult();
        }
        return AdmissionMapper.toResponse(
                admission, legacyType,
                summary == null ? null : summary.outstandingAmount(),
                visibleBilling);
    }

    private Map<UUID, BillingSummary> billingSummaries(Collection<UUID> admissionIds) {
        if (admissionIds.isEmpty() || !authorizationService.hasPermission("PATIENT_BILL_VIEW")) return Map.of();
        Map<UUID, BillingSummary> summaries = new HashMap<>();
        for (AdmissionRepository.AdmissionBalanceProjection projection
                : repository.findOutstandingBalancesByAdmissionIds(admissionIds)) {
            if (projection == null || projection.getAdmissionId() == null) continue;
            BigDecimal total = projection.getTotalCharges() == null ? BigDecimal.ZERO : projection.getTotalCharges();
            BigDecimal paid = projection.getPaidAmount() == null ? BigDecimal.ZERO : projection.getPaidAmount();
            BigDecimal outstanding = projection.getBalance() == null ? BigDecimal.ZERO : projection.getBalance();
            summaries.put(projection.getAdmissionId(),
                    new BillingSummary(total, paid, outstanding, projection.getBillNumber()));
        }
        return summaries;
    }

    private record BillingSummary(BigDecimal totalCharges, BigDecimal paidAmount,
                                  BigDecimal outstandingAmount, String billNumber) {
        private IpdBillingService.AdmissionBillingResult toBillingResult() {
            String paymentStatus = outstandingAmount.compareTo(BigDecimal.ZERO) <= 0
                    ? (paidAmount.compareTo(BigDecimal.ZERO) > 0 ? "PAID" : "UNPAID")
                    : paidAmount.compareTo(BigDecimal.ZERO) > 0 ? "PARTIALLY_PAID" : "UNPAID";
            return IpdBillingService.AdmissionBillingResult.paid(
                    null, billNumber, totalCharges, paidAmount, outstandingAmount, paymentStatus, null, null);
        }
    }

    private Map<UUID, com.hms.modules.ipd.entity.AdmissionType> legacyTypesFor(
            List<Admission> admissions, UUID organizationId) {
        List<UUID> ids = admissions.stream()
                .map(admission -> admission == null ? null : admission.getAdmissionTypeId())
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (ids.isEmpty()) return Map.of();
        Map<UUID, com.hms.modules.ipd.entity.AdmissionType> types = new HashMap<>();
        admissionTypeRepository.findByIdInAndOrganizationId(ids, organizationId)
                .forEach(type -> types.put(type.getId(), type));
        return types;
    }

    private void validatePatient(UUID patientId, UUID organizationId, UUID branchId) {
        Patient patient = patientRepository.findById(patientId).orElseThrow(() ->
                new ResourceNotFoundException("PATIENT_NOT_FOUND", "Patient not found"));
        if (!Objects.equals(patient.getOrganizationId(), organizationId)
                || (authorizationService.hasRole("RECEPTIONIST")
                    && !Objects.equals(patient.getBranchId(), branchId))) {
            throw new ResourceNotFoundException("PATIENT_NOT_FOUND", "Patient not found");
        }
    }

    private void validatePatientForAdmission(Patient patient, UUID organizationId, UUID branchId) {
        if (!Objects.equals(patient.getOrganizationId(), organizationId)
                || !Objects.equals(patient.getBranchId(), branchId)) {
            throw new ResourceNotFoundException("PATIENT_NOT_FOUND", "Patient not found");
        }
    }

    private void validateAdmittingDoctor(UUID doctorId, UUID organizationId, UUID branchId) {
        if (doctorId != null && !doctorProfileRepository.existsEligibleForAdmission(
                doctorId, organizationId, branchId)) {
            throw new ResourceNotFoundException("DOCTOR_NOT_FOUND",
                    "Doctor profile is not active or eligible for this branch.");
        }
    }

    private void requireViewAccess() {
        if (!authorizationService.hasRole("HOSPITAL_OWNER")) {
            authorizationService.requireAnyPermission("RECEP_ADMISSION_VIEW", "IPD_ADMISSION_VIEW");
        }
    }

    private void requireListViewAccess(String status) {
        if (authorizationService.hasRole("HOSPITAL_OWNER")
                || authorizationService.hasPermission("RECEP_ADMISSION_VIEW")
                || authorizationService.hasPermission("IPD_ADMISSION_VIEW")) {
            return;
        }
        String normalizedStatus = status == null ? "" : status.trim();
        if ("DISCHARGED".equalsIgnoreCase(normalizedStatus)) {
            authorizationService.requirePermission("IPD_DISCHARGE");
            return;
        }
        authorizationService.requirePermission("IPD_BED_TRANSFER");
        if (!"ADMITTED".equalsIgnoreCase(normalizedStatus)) {
            throw new AuthorizationException("ACCESS_DENIED",
                    "Bed transfer permission only allows viewing active admissions");
        }
    }

    private Admission require(UUID id) {
        UUID organizationId = authorizationService.requireOrganizationId();
        Admission admission = repository.findByIdAndOrganizationId(id, organizationId).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Admission not found"));
        if (!authorizationService.hasRole("HOSPITAL_OWNER")
                && !Objects.equals(admission.getBranchId(), authorizationService.requireBranchId())) {
            throw new ResourceNotFoundException(NOT_FOUND_CODE, "Admission not found");
        }
        return admission;
    }
}
