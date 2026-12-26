package com.hms.modules.patient.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.opd.service.NumberingService;
import com.hms.modules.patient.entity.Patient;
import com.hms.modules.patient.entity.PatientContact;
import com.hms.modules.patient.entity.PatientIdentifier;
import com.hms.modules.patient.mapper.PatientMapper;
import com.hms.modules.patient.dto.request.PatientRequest;
import com.hms.modules.patient.dto.response.PatientResponse;
import com.hms.modules.patient.repository.PatientRepository;
import com.hms.common.idempotency.IdempotencyService;
import com.hms.modules.master.repository.BloodGroupMasterRepository;
import com.hms.modules.master.repository.GenderMasterRepository;
import com.hms.modules.patient.dto.request.PatientRegistrationRules;

@Service
public class PatientService {

    private static final String NOT_FOUND_CODE = "PATIENT_NOT_FOUND";
    private static final String DUPLICATE_CODE = "PATIENT_DUPLICATE";
    private static final String DEFAULT_STATUS = "ACTIVE";
    private static final String INACTIVE_STATUS = "INACTIVE";
    private static final String DEFAULT_REGISTRATION_PATH = "NON_ABHA";
    private static final String AUDIT_MODULE = "PATIENT";
    private static final String AUDIT_ENTITY_TYPE = "Patient";
    private static final String UHID_SEQUENCE_TYPE = "PATIENT";
    private static final String UHID_PREFIX = "UHID";

    private final PatientRepository repository;
    private final NumberingService numberingService;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final GenderMasterRepository genderMasterRepository;
    private final BloodGroupMasterRepository bloodGroupMasterRepository;
    private final IdempotencyService idempotencyService;

    public PatientService(PatientRepository repository,
            NumberingService numberingService,
            AuthorizationService authorizationService,
            AuditService auditService,
            GenderMasterRepository genderMasterRepository,
            BloodGroupMasterRepository bloodGroupMasterRepository,
            IdempotencyService idempotencyService) {
        this.repository = repository;
        this.numberingService = numberingService;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.genderMasterRepository = genderMasterRepository;
        this.bloodGroupMasterRepository = bloodGroupMasterRepository;
        this.idempotencyService = idempotencyService;
    }

    @Transactional(readOnly = true)
    public PageResponse<PatientResponse> list(String q,
            String uhid,
            String status,
            UUID genderId,
            LocalDate dateOfBirth,
            int page,
            int size) {
        authorizationService.requirePermission("PATIENT_VIEW");
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = branchScope();
        Pageable pageable = PageRequests.of(page, size,
                Sort.by(Sort.Direction.ASC, "lastName").and(Sort.by(Sort.Direction.ASC, "firstName")));
        String query = blankToNull(q);
        String patientUhid = blankToNull(uhid);
        String patientStatus = blankToNull(status);
        Specification<Patient> criteria = (root, criteriaQuery, builder) -> {
            var predicates = new java.util.ArrayList<jakarta.persistence.criteria.Predicate>();
            predicates.add(builder.equal(root.get("organizationId"), organizationId));
            if (branchId != null)
                predicates.add(builder.equal(root.get("branchId"), branchId));
            if (patientStatus != null)
                predicates.add(builder.equal(root.get("status"), patientStatus));
            if (genderId != null)
                predicates.add(builder.equal(root.get("genderId"), genderId));
            if (dateOfBirth != null)
                predicates.add(builder.equal(root.get("dateOfBirth"), dateOfBirth));
            if (patientUhid != null)
                predicates.add(builder.equal(builder.lower(root.get("uhid")), patientUhid.toLowerCase(Locale.ROOT)));
            if (query != null) {
                for (String term : query.trim().split("\\s+")) {
                    if (term.isBlank()) {
                        continue;
                    }
                    String pattern = "%" + term.toLowerCase(Locale.ROOT) + "%";
                    var contactMatch = criteriaQuery.subquery(UUID.class);
                    var contact = contactMatch.from(PatientContact.class);
                    contactMatch.select(contact.get("patientId"));
                    contactMatch.where(
                            builder.equal(contact.get("patientId"), root.get("id")),
                            builder.like(builder.lower(contact.<String>get("contactValue")), pattern));

                    var identifierMatch = criteriaQuery.subquery(UUID.class);
                    var identifier = identifierMatch.from(PatientIdentifier.class);
                    identifierMatch.select(identifier.get("patientId"));
                    identifierMatch.where(
                            builder.equal(identifier.get("patientId"), root.get("id")),
                            builder.like(builder.lower(identifier.<String>get("identifierValue")), pattern));

                    predicates.add(builder.or(
                            builder.like(builder.lower(root.get("uhid")), pattern),
                            builder.like(builder.lower(root.get("firstName")), pattern),
                            builder.like(builder.lower(builder.coalesce(root.get("middleName"), "")), pattern),
                            builder.like(builder.lower(root.get("lastName")), pattern),
                            builder.exists(contactMatch),
                            builder.exists(identifierMatch)));
                }
            }
            return builder.and(predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
        Page<Patient> results = repository.findAll(criteria, pageable);
        return PageResponse.from(results, PatientMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public PatientResponse get(UUID id) {
        authorizationService.requirePermission("PATIENT_VIEW");
        return PatientMapper.toResponse(requireScoped(id));
    }

    @Transactional
    public PatientResponse create(PatientRequest request) {
        authorizationService.requirePermission("PATIENT_CREATE");
        return createAuthorized(request);
    }

    @Transactional
    public PatientResponse create(PatientRequest request, String idempotencyKey) {
        if (idempotencyKey == null) {
            return create(request);
        }
        return idempotencyService.executeWithAuthorization(
                idempotencyKey,
                "PATIENT_CREATE",
                request,
                PatientResponse.class,
                () -> authorizationService.requirePermission("PATIENT_CREATE"),
                () -> createAuthorized(request));
    }

    private PatientResponse createAuthorized(PatientRequest request) {
        validateRegistration(request);
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = branchScope();
        if ("STANDARD".equalsIgnoreCase(request.registrationMode()) && branchId != null
                && request.dateOfBirth() != null
                && !repository.findByOrganizationIdAndBranchIdAndFirstNameIgnoreCaseAndLastNameIgnoreCaseAndDateOfBirth(
                        organizationId, branchId, request.firstName().trim(), request.lastName().trim(),
                        request.dateOfBirth()).isEmpty()) {
            throw new ConflictException(DUPLICATE_CODE,
                    "A patient with the same name and date of birth already exists in this branch");
        }
        String uhid = numberingService.next(UHID_SEQUENCE_TYPE, organizationId, null, UHID_PREFIX);
        if (repository.existsByOrganizationIdAndUhid(organizationId, uhid)) {
            throw new ConflictException(DUPLICATE_CODE,
                    "A patient with the generated UHID already exists");
        }
        Patient entity = new Patient();
        PatientRequest registrationRequest = request;
        if ("EMERGENCY".equalsIgnoreCase(request.registrationMode())) {
            registrationRequest = new PatientRequest(
                    blankToNull(request.firstName()) == null ? "Unknown" : request.firstName(),
                    request.middleName(),
                    blankToNull(request.lastName()) == null ? "Emergency Patient" : request.lastName(),
                    request.dateOfBirth(),
                    request.genderId(),
                    request.bloodGroupId(),
                    request.maritalStatus(),
                    request.occupation(),
                    request.registrationMode(),
                    request.mobileNumber(),
                    request.phoneCountryCode());
        }
        PatientMapper.apply(entity, registrationRequest);
        entity.setOrganizationId(organizationId);
        entity.setBranchId(branchId);
        entity.setRegisteredBy(authorizationService.currentUserId());
        entity.setRegistrationPath(DEFAULT_REGISTRATION_PATH);
        entity.setRegistrationMode(request.registrationMode() == null
                ? "STANDARD"
                : request.registrationMode().toUpperCase(Locale.ROOT));
        entity.setUhid(uhid);
        entity.setStatus(DEFAULT_STATUS);
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        Patient saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "PATIENT_CREATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return PatientMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public boolean hasDuplicateMobile(String mobileNumber) {
        authorizationService.requirePermission("PATIENT_CREATE");
        if (!PatientRegistrationRules.isValidPhone(mobileNumber, "IN")) {
            throw new BusinessValidationException("PATIENT_MOBILE_INVALID",
                    "Enter a valid mobile number for the selected country");
        }
        return repository.countByOrganizationBranchAndMobileNumber(
                authorizationService.requireOrganizationId(), branchScope(), mobileNumber) > 0;
    }

    @Transactional
    public PatientResponse update(UUID id, PatientRequest request) {
        authorizationService.requirePermission("PATIENT_UPDATE");
        Patient entity = requireScoped(id);
        PatientMapper.apply(entity, request);
        entity.setUpdatedAt(Instant.now());
        Patient saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "PATIENT_UPDATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return PatientMapper.toResponse(saved);
    }

    @Transactional
    public PatientResponse archive(UUID id) {
        authorizationService.requirePermission("PATIENT_ARCHIVE");
        Patient entity = requireScoped(id);
        entity.setStatus(INACTIVE_STATUS);
        entity.setUpdatedAt(Instant.now());
        Patient saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "PATIENT_ARCHIVE", AUDIT_ENTITY_TYPE, saved.getId()));
        return PatientMapper.toResponse(saved);
    }

    private UUID branchScope() {
        if (authorizationService.hasRole("HOSPITAL_OWNER")
                || authorizationService.hasRole("SUPER_ADMIN")) {
            return null;
        }
        UUID branchId = authorizationService.requireBranchId();
        if (branchId == null) {
            throw new BusinessValidationException("BRANCH_ID_REQUIRED",
                    "An authorized branch context is required for patient access");
        }
        return branchId;
    }

    private Patient requireScoped(UUID id) {
        UUID organizationId = authorizationService.requireOrganizationId();
        var patient = branchScope() == null
                ? repository.findByIdAndOrganizationId(id, organizationId)
                : repository.findByIdAndOrganizationIdAndBranchId(
                        id, organizationId, authorizationService.requireBranchId());
        return patient
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Patient not found"));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private void validateRegistration(PatientRequest request) {
        boolean emergency = "EMERGENCY".equalsIgnoreCase(request.registrationMode());
        if (!PatientRegistrationRules.isValidRegistrationName(request.firstName(), !emergency)
                || !PatientRegistrationRules.isValidRegistrationName(request.lastName(), !emergency)
                || request.middleName() != null && !request.middleName().isBlank()
                        && !PatientRegistrationRules.isValidName(request.middleName())) {
            throw new BusinessValidationException("PATIENT_NAME_INVALID",
                    "Patient names must contain letters and valid name punctuation only");
        }
        if (request.dateOfBirth() != null && request.dateOfBirth().isAfter(LocalDate.now())) {
            throw new BusinessValidationException("PATIENT_DOB_INVALID",
                    "Date of birth cannot be in the future");
        }
        boolean standard = "STANDARD".equalsIgnoreCase(request.registrationMode());
        if (standard && request.dateOfBirth() == null) {
            throw new BusinessValidationException("PATIENT_DOB_REQUIRED",
                    "Date of birth is required for standard registration");
        }
        if (standard && request.genderId() == null) {
            throw new BusinessValidationException("PATIENT_GENDER_REQUIRED",
                    "Gender is required for standard registration");
        }
        if (standard && (request.mobileNumber() == null || request.mobileNumber().isBlank())) {
            throw new BusinessValidationException("PATIENT_MOBILE_REQUIRED",
                    "Mobile number is required for standard registration");
        }
        if (standard && (!PatientRegistrationRules.isSupportedCountryCode(request.phoneCountryCode())
                || !PatientRegistrationRules.isValidPhone(request.mobileNumber(), request.phoneCountryCode()))) {
            throw new BusinessValidationException("PATIENT_MOBILE_INVALID",
                    "Enter a valid mobile number for the selected country");
        }
        if (request.genderId() != null && genderMasterRepository != null
                && genderMasterRepository.findById(request.genderId())
                        .filter(master -> "ACTIVE".equalsIgnoreCase(master.getStatus())).isEmpty()) {
            throw new BusinessValidationException("PATIENT_GENDER_INVALID",
                    "Select an active gender option");
        }
        if (request.bloodGroupId() != null && bloodGroupMasterRepository != null
                && bloodGroupMasterRepository.findById(request.bloodGroupId())
                        .filter(master -> "ACTIVE".equalsIgnoreCase(master.getStatus())).isEmpty()) {
            throw new BusinessValidationException("PATIENT_BLOOD_GROUP_INVALID",
                    "Select an active blood group option");
        }
    }
}
