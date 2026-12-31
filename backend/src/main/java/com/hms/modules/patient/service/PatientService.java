package com.hms.modules.patient.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.DateTimeException;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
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
import com.hms.modules.patient.dto.response.PatientDirectoryResponse;
import com.hms.modules.patient.repository.PatientRepository;
import com.hms.modules.patient.repository.PatientContactRepository;
import com.hms.common.idempotency.IdempotencyService;
import com.hms.modules.master.repository.BloodGroupMasterRepository;
import com.hms.modules.master.repository.GenderMasterRepository;
import com.hms.modules.patient.dto.request.PatientRegistrationRules;

@Service
public class PatientService {

    private static final Set<String> PATIENT_SORT_FIELDS = Set.of(
            "createdAt", "id", "firstName", "middleName", "lastName", "uhid", "status", "dateOfBirth");

    private static final String NOT_FOUND_CODE = "PATIENT_NOT_FOUND";
    private static final String DUPLICATE_CODE = "PATIENT_DUPLICATE";
    private static final String DEFAULT_STATUS = "ACTIVE";
    private static final String INACTIVE_STATUS = "INACTIVE";
    // Local-only registration path; this does not create an FHIR or ABDM identity link.
    private static final String DEFAULT_REGISTRATION_PATH = "NON_ABHA";
    private static final String AUDIT_MODULE = "PATIENT";
    private static final String AUDIT_ENTITY_TYPE = "Patient";
    private static final String UHID_SEQUENCE_TYPE = "PATIENT";
    private static final String UHID_PREFIX = "UHID";

    private final PatientRepository repository;
    private final PatientContactRepository patientContactRepository;
    private final NumberingService numberingService;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final GenderMasterRepository genderMasterRepository;
    private final BloodGroupMasterRepository bloodGroupMasterRepository;
    private final IdempotencyService idempotencyService;
    private final JdbcTemplate jdbcTemplate;

    public PatientService(PatientRepository repository,
            PatientContactRepository patientContactRepository,
            NumberingService numberingService,
            AuthorizationService authorizationService,
            AuditService auditService,
            GenderMasterRepository genderMasterRepository,
            BloodGroupMasterRepository bloodGroupMasterRepository,
            IdempotencyService idempotencyService,
            JdbcTemplate jdbcTemplate) {
        this.repository = repository;
        this.patientContactRepository = patientContactRepository;
        this.numberingService = numberingService;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.genderMasterRepository = genderMasterRepository;
        this.bloodGroupMasterRepository = bloodGroupMasterRepository;
        this.idempotencyService = idempotencyService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public PageResponse<PatientResponse> list(String q,
            String uhid,
            String status,
            UUID genderId,
            LocalDate dateOfBirth,
            int page,
            int size) {
        return list(q, uhid, status, genderId, dateOfBirth, page, size, null);
    }

    @Transactional
    public PatientDirectoryResponse listDirectory(String q, String uhid, String status,
            UUID genderId, LocalDate dateOfBirth, String registrationMode,
            int page, int size, List<String> requestedSort) {
        PageResponse<PatientResponse> filtered = list(q, uhid, status, genderId, dateOfBirth,
                registrationMode, page, size, requestedSort);
        long totalCount = list(q, uhid, status, genderId, dateOfBirth, null, 0, 1, requestedSort)
                .totalElements();
        long standardCount = list(q, uhid, status, genderId, dateOfBirth, "STANDARD", 0, 1, requestedSort)
                .totalElements();
        long emergencyCount = list(q, uhid, status, genderId, dateOfBirth, "EMERGENCY", 0, 1, requestedSort)
                .totalElements();
        return PatientDirectoryResponse.from(filtered, totalCount, standardCount, emergencyCount);
    }

    @Transactional
    public PageResponse<PatientResponse> list(String q,
            String uhid,
            String status,
            UUID genderId,
            LocalDate dateOfBirth,
            int page,
            int size,
            List<String> requestedSort) {
        return list(q, uhid, status, genderId, dateOfBirth, null, page, size, requestedSort);
    }

    @Transactional
    public PageResponse<PatientResponse> list(String q,
            String uhid,
            String status,
            UUID genderId,
            LocalDate dateOfBirth,
            String registrationMode,
            int page,
            int size,
            List<String> requestedSort) {
        authorizationService.requirePermission("PATIENT_VIEW");
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = branchScope();
        Pageable pageable = PageRequests.of(page, size, patientSort(requestedSort));
        String patientRegistrationMode = blankToNull(registrationMode);
        if (patientRegistrationMode != null) {
            patientRegistrationMode = patientRegistrationMode.toUpperCase(Locale.ROOT);
            if (!Set.of("STANDARD", "EMERGENCY").contains(patientRegistrationMode)) {
                throw new BusinessValidationException("PATIENT_REGISTRATION_MODE_INVALID",
                        "Registration mode must be STANDARD or EMERGENCY");
            }
        }
        final String effectiveRegistrationMode = patientRegistrationMode;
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
            if (effectiveRegistrationMode != null)
                predicates.add(builder.equal(root.get("registrationMode"), effectiveRegistrationMode));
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
        java.util.Objects.requireNonNull(results, "Repository page must not be null");
        Map<UUID, String> mobileNumbers = new HashMap<>();
        Map<UUID, Instant> lastVisitTimes = new HashMap<>();
        if (!results.isEmpty()) {
            List<UUID> patientIds = results.getContent().stream()
                    .filter(java.util.Objects::nonNull)
                    .map(patient -> java.util.Objects.requireNonNull(patient).getId())
                    .toList();
            for (PatientContact contact : patientContactRepository.findMobileContactsForPatients(patientIds)) {
                mobileNumbers.putIfAbsent(contact.getPatientId(), contact.getContactValue());
            }
            for (PatientRepository.PatientLastVisitProjection visit :
                    repository.findLastVisitsForPatients(patientIds, organizationId, branchId)) {
                lastVisitTimes.put(visit.getPatientId(), visit.getLastVisitAt());
            }
        }
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "PATIENT_LIST", "PatientDirectory", null));
        return PageResponse.from(results, patient ->
                PatientMapper.toResponse(patient, mobileNumbers.get(patient.getId()), lastVisitTimes.get(patient.getId())));
    }

    private static Sort patientSort(List<String> requestedSort) {
        if (requestedSort == null || requestedSort.isEmpty()) {
            return Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
        }
        List<Sort.Order> orders = new java.util.ArrayList<>();
        for (String sort : requestedSort) {
            if (sort == null || sort.isBlank()) continue;
            String[] parts = sort.split(",", 2);
            String property = parts[0].trim();
            if (!PATIENT_SORT_FIELDS.contains(property)) continue;
            Sort.Direction direction = parts.length > 1 && "asc".equalsIgnoreCase(parts[1].trim())
                    ? Sort.Direction.ASC : Sort.Direction.DESC;
            orders.add(new Sort.Order(direction, property));
        }
        if (orders.isEmpty()) return Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
        if (orders.stream().noneMatch(order -> order.getProperty().equals("id"))) {
            orders.add(Sort.Order.desc("id"));
        }
        return Sort.by(orders);
    }

    @Transactional
    public PatientResponse get(UUID id) {
        authorizationService.requirePermission("PATIENT_VIEW");
        Patient patient = requireScoped(id);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "PATIENT_VIEW", AUDIT_ENTITY_TYPE, patient.getId()).withPatient(patient.getId()));
        return PatientMapper.toResponse(patient);
    }

    @Transactional(readOnly = true)
    public String registrationTimeZone() {
        authorizationService.requirePermission("PATIENT_VIEW");
        return hospitalZone(
                authorizationService.requireOrganizationId(),
                branchScope()).getId();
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
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = branchScope();
        PatientRequest registrationRequest = withRegistrationMode(
                request, request.registrationMode() == null ? "STANDARD" : request.registrationMode());
        validateRegistrationIdentity(registrationRequest, LocalDate.now(ZoneOffset.UTC));
        ZoneId zone = hospitalZone(organizationId, branchId);
        validateRegistration(registrationRequest, PatientAge.dateInZone(Instant.now(), zone));
        if ("STANDARD".equalsIgnoreCase(registrationRequest.registrationMode()) && branchId != null
                && registrationRequest.dateOfBirth() != null
                && !repository.findByOrganizationIdAndBranchIdAndFirstNameIgnoreCaseAndLastNameIgnoreCaseAndDateOfBirth(
                        organizationId, branchId, registrationRequest.firstName().trim(),
                        blankToNull(registrationRequest.lastName()) == null
                                ? null : registrationRequest.lastName().trim(),
                        registrationRequest.dateOfBirth()).isEmpty()) {
            throw new ConflictException(DUPLICATE_CODE,
                    "A patient with the same name and date of birth already exists in this branch");
        }
        String uhid = numberingService.next(UHID_SEQUENCE_TYPE, organizationId, null, UHID_PREFIX);
        if (repository.existsByOrganizationIdAndUhid(organizationId, uhid)) {
            throw new ConflictException(DUPLICATE_CODE,
                    "A patient with the generated UHID already exists");
        }
        Patient entity = new Patient();
        if ("EMERGENCY".equalsIgnoreCase(request.registrationMode())) {
            registrationRequest = withNames(
                    registrationRequest,
                    blankToNull(registrationRequest.firstName()) == null ? "Unknown" : registrationRequest.firstName(),
                    registrationRequest.middleName(),
                    blankToNull(registrationRequest.lastName()) == null
                            ? "Emergency Patient" : registrationRequest.lastName());
        }
        PatientMapper.apply(entity, registrationRequest);
        entity.setOrganizationId(organizationId);
        entity.setBranchId(branchId);
        entity.setRegisteredBy(authorizationService.currentUserId());
        entity.setRegistrationPath(DEFAULT_REGISTRATION_PATH);
        entity.setRegistrationMode(registrationRequest.registrationMode().toUpperCase(Locale.ROOT));
        entity.setUhid(uhid);
        entity.setStatus(DEFAULT_STATUS);
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        Patient saved = repository.save(entity);
        if (saved == null) {
            throw new BusinessValidationException("PATIENT_SAVE_FAILED",
                    "Patient could not be saved");
        }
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
        boolean reconcileEmergencyIdentity = "EMERGENCY".equalsIgnoreCase(entity.getRegistrationMode());
        String previousName = patientName(entity);
        LocalDate previousDateOfBirth = entity.getDateOfBirth();
        UUID previousGenderId = entity.getGenderId();
        String updateMode = request.registrationMode() == null
                ? (entity.getRegistrationMode() == null ? "STANDARD" : entity.getRegistrationMode())
                : request.registrationMode();
        PatientRequest updateRequest = withRegistrationMode(request, updateMode);
        validateRegistration(updateRequest,
                PatientAge.dateInZone(Instant.now(), hospitalZone(entity.getOrganizationId(), entity.getBranchId())));
        PatientMapper.apply(entity, updateRequest);
        Instant updatedAt = Instant.now();
        UUID updatedBy = authorizationService.currentUserId();
        entity.setUpdatedAt(updatedAt);
        entity.setUpdatedBy(updatedBy);
        Patient saved = repository.save(entity);
        if (reconcileEmergencyIdentity) {
            jdbcTemplate.update("""
                    INSERT INTO patient_identity_reconciliation_audit
                    (id, patient_id, organization_id, branch_id, updated_by, updated_at, previous_values, new_values)
                    VALUES (CAST(? AS uuid), CAST(? AS uuid), CAST(? AS uuid), CAST(? AS uuid),
                            CAST(? AS uuid), CAST(? AS timestamptz),
                            jsonb_build_object('name', CAST(? AS text),
                                               'dateOfBirth', CAST(? AS text),
                                               'genderId', CAST(? AS text)),
                            jsonb_build_object('name', CAST(? AS text),
                                               'dateOfBirth', CAST(? AS text),
                                               'genderId', CAST(? AS text)))
                    """,
                    UUID.randomUUID(), saved.getId(), saved.getOrganizationId(), saved.getBranchId(), updatedBy,
                    java.sql.Timestamp.from(updatedAt),
                    previousName,
                    previousDateOfBirth == null ? null : previousDateOfBirth.toString(),
                    previousGenderId == null ? null : previousGenderId.toString(),
                    patientName(saved),
                    saved.getDateOfBirth() == null ? null : saved.getDateOfBirth().toString(),
                    saved.getGenderId() == null ? null : saved.getGenderId().toString());
        }
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "PATIENT_UPDATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return PatientMapper.toResponse(saved);
    }

    private static String patientName(Patient patient) {
        return java.util.stream.Stream.of(patient.getFirstName(), patient.getMiddleName(), patient.getLastName())
                .filter(value -> value != null && !value.isBlank())
                .collect(java.util.stream.Collectors.joining(" "));
    }

    private static PatientRequest withRegistrationMode(PatientRequest request, String registrationMode) {
        return new PatientRequest(request.firstName(), request.middleName(), request.lastName(),
                request.dateOfBirth(), request.genderId(), request.bloodGroupId(), request.maritalStatus(),
                request.occupation(), registrationMode, request.mobileNumber(), request.phoneCountryCode());
    }

    private static PatientRequest withNames(PatientRequest request, String firstName, String middleName, String lastName) {
        return new PatientRequest(firstName, middleName, lastName, request.dateOfBirth(), request.genderId(),
                request.bloodGroupId(), request.maritalStatus(), request.occupation(), request.registrationMode(),
                request.mobileNumber(), request.phoneCountryCode());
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

    private void validateRegistrationIdentity(PatientRequest request, LocalDate today) {
        boolean emergency = "EMERGENCY".equalsIgnoreCase(request.registrationMode());
        boolean standard = "STANDARD".equalsIgnoreCase(request.registrationMode());
        if (!standard && !emergency) {
            throw new BusinessValidationException("PATIENT_REGISTRATION_MODE_INVALID",
                    "Registration mode must be STANDARD or EMERGENCY");
        }
        if (!PatientRegistrationRules.isValidRegistrationName(request.firstName(), !emergency)
                || !PatientRegistrationRules.isValidRegistrationName(request.lastName(), false)
                || request.middleName() != null && !request.middleName().isBlank()
                        && !PatientRegistrationRules.isValidName(request.middleName())) {
            throw new BusinessValidationException("PATIENT_NAME_INVALID",
                    "Patient names must contain letters and valid name punctuation only");
        }
        validateDateOfBirth(request.dateOfBirth(), today);
    }

    private void validateRegistration(PatientRequest request, LocalDate today) {
        boolean emergency = "EMERGENCY".equalsIgnoreCase(request.registrationMode());
        boolean standard = "STANDARD".equalsIgnoreCase(request.registrationMode());
        if (!standard && !emergency) {
            throw new BusinessValidationException("PATIENT_REGISTRATION_MODE_INVALID",
                    "Registration mode must be STANDARD or EMERGENCY");
        }
        if (!PatientRegistrationRules.isValidRegistrationName(request.firstName(), !emergency)
                || !PatientRegistrationRules.isValidRegistrationName(request.lastName(), false)
                || request.middleName() != null && !request.middleName().isBlank()
                        && !PatientRegistrationRules.isValidName(request.middleName())) {
            throw new BusinessValidationException("PATIENT_NAME_INVALID",
                    "Patient names must contain letters and valid name punctuation only");
        }
        validateDateOfBirth(request.dateOfBirth(), today);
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

        private static void validateDateOfBirth(LocalDate dateOfBirth, LocalDate today) {
            if (dateOfBirth != null && dateOfBirth.isAfter(today)) {
                throw new BusinessValidationException("PATIENT_DOB_INVALID",
                        "Date of birth cannot be in the future");
        }
        }

        private ZoneId hospitalZone(UUID organizationId, UUID branchId) {
            String configuredZone = jdbcTemplate.queryForObject("""
                    SELECT COALESCE(NULLIF(b.timezone, ''), NULLIF(o.timezone, ''), 'Asia/Kolkata')
                    FROM organizations o
                    LEFT JOIN branches b ON b.organization_id = o.id AND b.id = ?
                    WHERE o.id = ?
                    """, String.class, branchId, organizationId);
            try {
                return ZoneId.of(configuredZone == null || configuredZone.isBlank()
                        ? "Asia/Kolkata"
                        : configuredZone);
            } catch (DateTimeException exception) {
                throw new BusinessValidationException("HOSPITAL_TIMEZONE_INVALID",
                        "The hospital timezone is invalid. Update the hospital settings before registering patients.");
        }
        }
    }
