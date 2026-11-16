package com.hms.modules.pricing.service;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.doctor.entity.DoctorFee;
import com.hms.modules.doctor.entity.DoctorProfile;
import com.hms.modules.doctor.repository.DoctorFeeRepository;
import com.hms.modules.doctor.repository.DoctorProfileRepository;
import com.hms.modules.laboratory.entity.LabTestMaster;
import com.hms.modules.laboratory.repository.LabTestMasterRepository;
import com.hms.modules.pricing.dto.request.ServicePriceVersionCreateRequest;
import com.hms.modules.pricing.dto.response.PricingCatalogResponse;
import com.hms.modules.pricing.dto.response.ServicePriceVersionResponse;
import com.hms.modules.pricing.entity.ServicePriceVersion;
import com.hms.modules.pricing.repository.ServicePriceVersionRepository;
import com.hms.modules.branch.entity.Branch;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.modules.radiology.entity.RadiologyProcedure;
import com.hms.modules.radiology.repository.RadiologyProcedureRepository;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.repository.UserRepository;
import com.hms.modules.staff.repository.StaffInvitationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Owner-managed, versioned service pricing (FLOW-08 Service & Pricing Management).
 *
 * <p>Money columns on service_price_versions are immutable: a price change inserts
 * a new version, supersedes the previous ACTIVE one (status/effective_to only), and
 * write-through updates the live catalog price (lab_test_masters.price,
 * radiology_procedures.price, doctor_fees.fee). Future effective dates create
 * SCHEDULED versions that are lazily activated on subsequent owner pricing reads.</p>
 */
@Service
public class OwnerPricingService {

    private static final List<String> KINDS = List.of(
            ServicePriceVersion.KIND_DOCTOR_FEE,
            ServicePriceVersion.KIND_LAB_TEST,
            ServicePriceVersion.KIND_RADIOLOGY_PROCEDURE);

    private final AuthorizationService authorization;
    private final AuditService auditService;
    private final ServicePriceVersionRepository versionRepository;
    private final LabTestMasterRepository labTestMasterRepository;
    private final RadiologyProcedureRepository radiologyProcedureRepository;
    private final DoctorProfileRepository doctorProfileRepository;
    private final DoctorFeeRepository doctorFeeRepository;
    private final UserRepository userRepository;
    private final StaffInvitationRepository staffInvitationRepository;
    private final BranchRepository branchRepository;
    private final OrganizationRepository organizationRepository;
    private final com.hms.modules.appointment.repository.AppointmentTypeRepository appointmentTypeRepository;
    private final OwnerPricingImpactService impactService;

    public OwnerPricingService(AuthorizationService authorization,
                               AuditService auditService,
                               ServicePriceVersionRepository versionRepository,
                               LabTestMasterRepository labTestMasterRepository,
                               RadiologyProcedureRepository radiologyProcedureRepository,
                               DoctorProfileRepository doctorProfileRepository,
                               DoctorFeeRepository doctorFeeRepository,
                               UserRepository userRepository,
                               StaffInvitationRepository staffInvitationRepository,
                               BranchRepository branchRepository,
                               OrganizationRepository organizationRepository,
                               com.hms.modules.appointment.repository.AppointmentTypeRepository appointmentTypeRepository,
                               OwnerPricingImpactService impactService) {
        this.authorization = authorization;
        this.auditService = auditService;
        this.versionRepository = versionRepository;
        this.labTestMasterRepository = labTestMasterRepository;
        this.radiologyProcedureRepository = radiologyProcedureRepository;
        this.doctorProfileRepository = doctorProfileRepository;
        this.doctorFeeRepository = doctorFeeRepository;
        this.userRepository = userRepository;
        this.staffInvitationRepository = staffInvitationRepository;
        this.branchRepository = branchRepository;
        this.organizationRepository = organizationRepository;
        this.appointmentTypeRepository = appointmentTypeRepository;
        this.impactService = impactService;
    }

    // ------------------------------------------------------------------ Catalog

    @Transactional
    public PricingCatalogResponse getCatalog(String serviceKind, UUID branchId, String search) {
        UUID organizationId = requireOwnerAndOrg();
        String kind = normalizeKind(serviceKind);
        activateDueVersions(organizationId);
        String currency = currencyOf(organizationId);
        String searchTrimmed = search == null || search.isBlank() ? null : search.trim();
        Map<UUID, ServicePriceVersion> scheduled = new HashMap<>();
        if (ServicePriceVersion.KIND_LAB_TEST.equals(kind)
                || ServicePriceVersion.KIND_RADIOLOGY_PROCEDURE.equals(kind)) {
            for (ServicePriceVersion version : versionRepository.findVersions(
                    organizationId, kind, null, null, ServicePriceVersion.STATUS_SCHEDULED)) {
                scheduled.merge(version.getServiceId(), version,
                        (left, right) -> left.getEffectiveFrom().isBefore(right.getEffectiveFrom()) ? left : right);
            }
        }

        List<PricingCatalogResponse.CatalogItem> items = new ArrayList<>();
        UUID effectiveBranch = null;
        if (ServicePriceVersion.KIND_DOCTOR_FEE.equals(kind)) {
            effectiveBranch = requireBranch(organizationId, branchId);
            items = doctorCatalogItems(organizationId, effectiveBranch);
        } else if (ServicePriceVersion.KIND_LAB_TEST.equals(kind)) {
            Map<UUID, ServicePriceVersion> active = activeVersionIndex(organizationId, kind, null);
            for (LabTestMaster test : labTestMasterRepository.listForOwner(organizationId, null, searchTrimmed)) {
                ServicePriceVersion version = active.get(test.getId());
                ServicePriceVersion nextVersion = scheduled.get(test.getId());
                items.add(new PricingCatalogResponse.CatalogItem(
                        test.getId(), test.getCode(), test.getName(), test.getDescription(),
                        test.getStatus(),
                        version != null ? version.getPrice() : test.getPrice(),
                        version != null ? version.getPreviousPrice() : null,
                        version != null ? version.getId() : null,
                        version != null ? version.getEffectiveFrom() : null,
                        null, null,
                        nextVersion == null ? null : nextVersion.getPrice(),
                        nextVersion == null ? null : nextVersion.getEffectiveFrom(),
                        (version == null && (test.getPrice() == null || test.getPrice().signum() <= 0))
                                ? "PRICING_REQUIRED" : "CONFIGURED"));
            }
        } else {
            Map<UUID, ServicePriceVersion> active = activeVersionIndex(organizationId, kind, null);
            for (RadiologyProcedure procedure : radiologyProcedureRepository.listForOwner(organizationId, null, searchTrimmed)) {
                ServicePriceVersion version = active.get(procedure.getId());
                ServicePriceVersion nextVersion = scheduled.get(procedure.getId());
                items.add(new PricingCatalogResponse.CatalogItem(
                        procedure.getId(), procedure.getCode(), procedure.getName(), null,
                        procedure.getStatus(),
                        version != null ? version.getPrice() : procedure.getPrice(),
                        version != null ? version.getPreviousPrice() : null,
                        version != null ? version.getId() : null,
                        version != null ? version.getEffectiveFrom() : null,
                        null, null,
                        nextVersion == null ? null : nextVersion.getPrice(),
                        nextVersion == null ? null : nextVersion.getEffectiveFrom(),
                        (version == null && (procedure.getPrice() == null || procedure.getPrice().signum() <= 0))
                                ? "PRICING_REQUIRED" : "CONFIGURED"));
            }
        }
        return new PricingCatalogResponse(kind, effectiveBranch, currency, Instant.now(), items);
    }

    private List<PricingCatalogResponse.CatalogItem> doctorCatalogItems(UUID organizationId, UUID branchId) {
        List<PricingCatalogResponse.CatalogItem> items = new ArrayList<>();
        List<DoctorProfile> doctors = doctorProfileRepository.findByOrganization(organizationId, null);
        Map<UUID, ServicePriceVersion> active = activeVersionIndex(
                organizationId, ServicePriceVersion.KIND_DOCTOR_FEE, branchId);
        for (DoctorProfile doctor : doctors) {
            BigDecimal fee = null;
            BigDecimal previous = null;
            UUID versionId = null;
            Instant effectiveFrom = null;
            Instant upcomingEffectiveFrom = null;
            BigDecimal upcomingPrice = null;
            ServicePriceVersion version = active.get(doctor.getId());
            if (version != null) {
                fee = version.getPrice();
                previous = version.getPreviousPrice();
                versionId = version.getId();
                effectiveFrom = version.getEffectiveFrom();
            } else {
                DoctorFee legacy = doctorFeeRepository
                        .findFirstByDoctorIdAndBranchIdAndAppointmentTypeIdIsNullOrderByEffectiveFromDesc(
                                doctor.getId(), branchId)
                        .orElse(null);
                if (legacy != null) {
                    fee = legacy.getFee();
                    effectiveFrom = legacy.getEffectiveFrom();
                }
            }
            List<ServicePriceVersion> upcoming = versionRepository.findVersions(
                    organizationId, ServicePriceVersion.KIND_DOCTOR_FEE, doctor.getId(),
                    branchId, ServicePriceVersion.STATUS_SCHEDULED);
            ServicePriceVersion nextVersion = upcoming.stream()
                    .filter(candidate -> candidate.getAppointmentTypeId() == null)
                    .min((left, right) -> left.getEffectiveFrom().compareTo(right.getEffectiveFrom()))
                    .orElse(null);
            if (nextVersion != null) {
                upcomingEffectiveFrom = nextVersion.getEffectiveFrom();
                upcomingPrice = nextVersion.getPrice();
            }
            User user = doctor.getUserId() == null ? null
                    : userRepository.findById(doctor.getUserId()).orElse(null);
            String name = user == null ? null
                    : ((user.getFirstName() == null ? "" : user.getFirstName()) + " "
                            + (user.getLastName() == null ? "" : user.getLastName())).trim();
            String doctorLevel = doctor.getUserId() == null ? null : staffInvitationRepository
                    .findFirstByUserIdAndRoleCodeIgnoreCaseOrderByCreatedAtDesc(doctor.getUserId(), "DOCTOR")
                    .map(invitation -> invitation.getDoctorLevel())
                    .filter(level -> level != null && !level.isBlank())
                    .orElse(null);
            String displayName = name == null || name.isBlank() ? "Doctor" : "Dr. " + name;
            if (doctorLevel != null) {
                displayName += " — " + doctorLevel;
            }
            items.add(new PricingCatalogResponse.CatalogItem(
                    doctor.getId(), doctor.getMedicalRegistrationNumber(),
                    displayName,
                    doctor.getQualification(), doctor.getStatus(),
                    fee, previous, versionId, effectiveFrom,
                    doctor.getSpecialization(), doctor.getUserId(), upcomingPrice, upcomingEffectiveFrom,
                    fee == null ? "PRICING_REQUIRED" : "CONFIGURED"));
        }
        return items;
    }

    // ----------------------------------------------------------------- Versions

    @Transactional
    public List<ServicePriceVersionResponse> listVersions(String serviceKind, UUID serviceId, UUID branchId) {
        UUID organizationId = requireOwnerAndOrg();
        String kind = normalizeKind(serviceKind);
        activateDueVersions(organizationId);
        List<ServicePriceVersion> versions = versionRepository.findVersions(
                organizationId, kind, serviceId, branchId, null);
        List<ServicePriceVersionResponse> responses = new ArrayList<>();
        Map<UUID, String[]> names = new HashMap<>();
        Map<UUID, String> branches = new HashMap<>();
        for (ServicePriceVersion version : versions) {
            String[] name = names.computeIfAbsent(version.getServiceId(),
                    id -> resolveServiceName(kind, id));
            String branchName = null;
            if (version.getBranchId() != null) {
                branchName = branches.computeIfAbsent(version.getBranchId(), id ->
branchRepository.findById(id).map(branch -> branch.getName()).orElse(null));
            }
            responses.add(toResponse(version, name[0], name[1], branchName));
        }
        return responses;
    }

    @Transactional
    public ServicePriceVersionResponse create(ServicePriceVersionCreateRequest request) {
        UUID organizationId = requireOwnerAndOrg();
        String kind = normalizeKind(request.serviceKind());
        if (ServicePriceVersion.KIND_RADIOLOGY_PROCEDURE.equals(kind)) {
            throw new BusinessValidationException("RADIOLOGY_PRICING_PREVIEW_REQUIRED",
                    "Use Radiology Pricing to preview and publish immutable prices");
        }
        if (ServicePriceVersion.KIND_LAB_TEST.equals(kind)) {
            throw new BusinessValidationException("LAB_PRICING_PREVIEW_REQUIRED",
                    "Use Laboratory Pricing to preview and publish immutable prices");
        }
        if (ServicePriceVersion.KIND_DOCTOR_FEE.equals(kind)) {
            if (request.branchId() != null) requireBranch(organizationId, request.branchId());
            throw new BusinessValidationException("PAIRED_FEE_PUBLICATION_REQUIRED",
                    "Use Doctor Fee Management to preview and publish both consultation fees together");
        }
        BigDecimal price = request.price();
        if (price == null || price.signum() < 0) {
            throw new BusinessValidationException("PRICING_INVALID_PRICE",
                    "price must not be null or negative");
        }
        Instant effectiveFrom = request.effectiveFrom() != null ? request.effectiveFrom() : Instant.now();

        UUID branchId = null;
        UUID appointmentTypeId = null;
        String serviceName;
        String serviceCode = null;
        BigDecimal catalogPrice = null;
        String currency = request.currencyCode() != null
                ? request.currencyCode().trim().toUpperCase(Locale.ROOT)
                : currencyOf(organizationId);

        if (ServicePriceVersion.KIND_DOCTOR_FEE.equals(kind)) {
            branchId = requireBranch(organizationId, request.branchId());
            DoctorProfile doctor = doctorProfileRepository.findById(request.serviceId())
                    .orElseThrow(() -> new ResourceNotFoundException("DOCTOR_NOT_FOUND", "Doctor not found"));
            User doctorUser = doctor.getUserId() == null ? null
                    : userRepository.findById(doctor.getUserId()).orElse(null);
            if (doctorUser == null || !organizationId.equals(doctorUser.getOrganizationId())) {
                throw new AuthorizationException("DOCTOR_ACCESS_DENIED",
                        "Doctor does not belong to your organization");
            }
            appointmentTypeId = request.appointmentTypeId();
            if (appointmentTypeId != null && !appointmentTypeRepository.existsAvailable(
                    appointmentTypeId, organizationId, branchId)) {
                throw new BusinessValidationException("APPOINTMENT_TYPE_NOT_AVAILABLE",
                        "Appointment type not found in this branch organization");
            }
            serviceName = ((doctorUser.getFirstName() == null ? "" : doctorUser.getFirstName()) + " "
                    + (doctorUser.getLastName() == null ? "" : doctorUser.getLastName())).trim();
            serviceCode = doctor.getMedicalRegistrationNumber();
            catalogPrice = (appointmentTypeId == null
                    ? doctorFeeRepository.findFirstByDoctorIdAndBranchIdAndAppointmentTypeIdIsNullOrderByEffectiveFromDesc(
                            doctor.getId(), branchId)
                    : doctorFeeRepository.findFirstByDoctorIdAndBranchIdAndAppointmentTypeIdOrderByEffectiveFromDesc(
                            doctor.getId(), branchId, appointmentTypeId))
.map(doctorFee -> doctorFee.getFee())
                    .orElse(null);
        } else if (ServicePriceVersion.KIND_LAB_TEST.equals(kind)) {
            LabTestMaster test = labTestMasterRepository.findById(request.serviceId())
                    .orElseThrow(() -> new ResourceNotFoundException("LAB_TEST_NOT_FOUND",
                            "Laboratory test not found"));
            if (!organizationId.equals(test.getOrganizationId())) {
                throw new AuthorizationException("ORGANIZATION_ACCESS_DENIED",
                        "Laboratory test belongs to a different organization");
            }
            serviceName = test.getName();
            serviceCode = test.getCode();
            catalogPrice = test.getPrice();
        } else {
            RadiologyProcedure procedure = radiologyProcedureRepository.findById(request.serviceId())
                    .orElseThrow(() -> new ResourceNotFoundException("RADIOLOGY_PROCEDURE_NOT_FOUND",
                            "Radiology procedure not found"));
            if (!organizationId.equals(procedure.getOrganizationId())) {
                throw new AuthorizationException("ORGANIZATION_ACCESS_DENIED",
                        "Radiology procedure belongs to a different organization");
            }
            serviceName = procedure.getName();
            serviceCode = procedure.getCode();
            // New radiology prices are sourced only from immutable price versions.
            // The legacy catalog column is a projection and must not be treated as history.
            catalogPrice = versionRepository.findVersions(organizationId, kind, request.serviceId(), null, null)
                    .stream()
                    .filter(existing -> !ServicePriceVersion.STATUS_CANCELLED.equals(existing.getStatus()))
                    .max((left, right) -> left.getEffectiveFrom().compareTo(right.getEffectiveFrom()))
                    .map(existing -> existing.getPrice())
                    .orElse(null);
        }

        if (versionRepository.findScheduledConflicts(organizationId, kind, request.serviceId(),
                appointmentTypeId, branchId, ServicePriceVersion.STATUS_SCHEDULED,
                effectiveFrom).stream().findAny().isPresent()) {
            throw new BusinessValidationException("PRICING_EFFECTIVE_TIME_CONFLICT",
                    "A scheduled price version already exists for this service and pricing scope");
        }

        ServicePriceVersion active = versionRepository
                .findActive(kind, request.serviceId(), appointmentTypeId, branchId,
                        ServicePriceVersion.STATUS_ACTIVE)
                .orElse(null);
        BigDecimal previousPrice = active != null ? active.getPrice() : catalogPrice;

        ServicePriceVersion version = new ServicePriceVersion();
        version.setOrganizationId(organizationId);
        version.setBranchId(branchId);
        version.setServiceKind(kind);
        version.setServiceId(request.serviceId());
        version.setAppointmentTypeId(appointmentTypeId);
        version.setPreviousPrice(previousPrice);
        version.setPrice(price);
        version.setCurrencyCode(currency);
        version.setEffectiveFrom(effectiveFrom);
        version.setStatus(effectiveFrom.isAfter(Instant.now())
                ? ServicePriceVersion.STATUS_SCHEDULED
                : ServicePriceVersion.STATUS_ACTIVE);
        version.setChangeReason(request.changeReason());
        version.setCreatedBy(authorization.currentUserId());
        version.setCreatedAt(Instant.now());
        version.setUpdatedAt(Instant.now());

        if (ServicePriceVersion.STATUS_ACTIVE.equals(version.getStatus())) {
            supersedeCurrentActive(kind, request.serviceId(), appointmentTypeId, branchId, effectiveFrom);
            writeThrough(version);
        }
        ServicePriceVersion saved = versionRepository.save(version);

        auditService.record(AuditService.AuditEntry
                .of("PRICING", "CREATE_PRICE_VERSION", "ServicePriceVersion", saved.getId())
                .withOrganization(organizationId)
                .withSnapshot(
                        Map.of("serviceKind", kind, "serviceId", String.valueOf(request.serviceId()),
                                "previousPrice", String.valueOf(previousPrice)),
                        Map.of("price", String.valueOf(price),
                                "status", saved.getStatus(),
                                "effectiveFrom", saved.getEffectiveFrom().toString())));

        return toResponse(saved, serviceName, serviceCode,
                branchId == null ? null : branchRepository.findById(branchId)
.map(branch -> branch.getName()).orElse(null));
    }

    @Transactional
    public List<ServicePriceVersionResponse> createBulk(List<ServicePriceVersionCreateRequest> updates) {
        requireOwnerAndOrg();
        if (updates == null || updates.isEmpty()) {
            throw new BusinessValidationException("PRICING_BULK_EMPTY", "At least one price update is required");
        }
        return updates.stream().map(this::create).toList();
    }

    @Transactional
    public ServicePriceVersionResponse cancel(UUID versionId) {
        UUID organizationId = requireOwnerAndOrg();
        ServicePriceVersion version = versionRepository.findByIdAndOrganizationId(versionId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("PRICE_VERSION_NOT_FOUND",
                        "Price version not found"));
        if (ServicePriceVersion.KIND_RADIOLOGY_PROCEDURE.equals(version.getServiceKind())) {
            throw new BusinessValidationException("RADIOLOGY_HISTORY_IMMUTABLE", "Use a compensating radiology price revision");
        }
        if (!ServicePriceVersion.STATUS_SCHEDULED.equals(version.getStatus())) {
            throw new BusinessValidationException("PRICE_VERSION_NOT_CANCELLABLE",
                    "Only scheduled versions can be cancelled; create a new version to change an active price");
        }
        version.setStatus(ServicePriceVersion.STATUS_CANCELLED);
        version.setUpdatedAt(Instant.now());
        ServicePriceVersion saved = versionRepository.save(version);
        String[] name = resolveServiceName(saved.getServiceKind(), saved.getServiceId());
        auditService.record(AuditService.AuditEntry
                .of("PRICING", "CANCEL_PRICE_VERSION", "ServicePriceVersion", saved.getId())
                .withOrganization(organizationId));
        return toResponse(saved, name[0], name[1],
                saved.getBranchId() == null ? null : branchRepository.findById(saved.getBranchId())
.map(branch -> branch.getName()).orElse(null));
    }

    // ------------------------------------------------------------------- Impact

    @Transactional
    public com.hms.modules.pricing.dto.response.PricingImpactResponse impact(UUID versionId, Instant from, Instant to) {
        UUID organizationId = requireOwnerAndOrg();
        activateDueVersions(organizationId);
        return impactService.computeImpact(organizationId, versionId, from, to);
    }

    // -------------------------------------------------------------- Activation

    /**
     * Lazily activates due SCHEDULED versions for this organization (no cron
     * dependency). Each activation first supersedes the current ACTIVE version,
     * then flushes before flipping the new row to ACTIVE so the partial unique
     * index is never violated mid-transaction.
     */
    private void activateDueVersions(UUID organizationId) {
        Instant now = Instant.now();
        for (ServicePriceVersion due : versionRepository.findDue(
                organizationId, ServicePriceVersion.STATUS_SCHEDULED, now)) {
            if (ServicePriceVersion.KIND_RADIOLOGY_PROCEDURE.equals(due.getServiceKind())) continue;
            supersedeCurrentActive(due.getServiceKind(), due.getServiceId(),
                    due.getAppointmentTypeId(), due.getBranchId(), due.getEffectiveFrom());
            due.setStatus(ServicePriceVersion.STATUS_ACTIVE);
            due.setUpdatedAt(now);
            versionRepository.save(due);
            writeThrough(due);
            auditService.record(AuditService.AuditEntry
                    .of("PRICING", "ACTIVATE_PRICE_VERSION", "ServicePriceVersion", due.getId())
                    .withOrganization(organizationId));
        }
    }

    private void supersedeCurrentActive(String kind, UUID serviceId, UUID appointmentTypeId,
                                        UUID branchId, Instant effectiveFrom) {
        versionRepository.findActive(kind, serviceId, appointmentTypeId, branchId,
                        ServicePriceVersion.STATUS_ACTIVE)
                .ifPresent(current -> {
                    current.setStatus(ServicePriceVersion.STATUS_SUPERSEDED);
                    current.setEffectiveTo(effectiveFrom);
                    current.setUpdatedAt(Instant.now());
                    versionRepository.saveAndFlush(current);
                });
    }

    /**
     * Projects the version's price onto the live catalog row so existing
     * clinical/billing flows read the current price.
     */
    private void writeThrough(ServicePriceVersion version) {
        Instant now = Instant.now();
        if (ServicePriceVersion.KIND_LAB_TEST.equals(version.getServiceKind())) {
            LabTestMaster test = labTestMasterRepository.findById(version.getServiceId())
                    .orElseThrow(() -> new ResourceNotFoundException("LAB_TEST_NOT_FOUND",
                            "Laboratory test not found"));
            test.setPrice(version.getPrice());
            test.setUpdatedAt(now);
            labTestMasterRepository.save(test);
        } else if (ServicePriceVersion.KIND_RADIOLOGY_PROCEDURE.equals(version.getServiceKind())) {
            RadiologyProcedure procedure = radiologyProcedureRepository.findById(version.getServiceId())
                    .orElseThrow(() -> new ResourceNotFoundException("RADIOLOGY_PROCEDURE_NOT_FOUND",
                            "Radiology procedure not found"));
            procedure.setPrice(version.getPrice());
            procedure.setUpdatedAt(now);
            radiologyProcedureRepository.save(procedure);
        } else {
            DoctorFee fee = (version.getAppointmentTypeId() == null
                    ? doctorFeeRepository.findFirstByDoctorIdAndBranchIdAndAppointmentTypeIdIsNullOrderByEffectiveFromDesc(
                            version.getServiceId(), version.getBranchId())
                    : doctorFeeRepository.findFirstByDoctorIdAndBranchIdAndAppointmentTypeIdOrderByEffectiveFromDesc(
                            version.getServiceId(), version.getBranchId(), version.getAppointmentTypeId()))
                    .orElseGet(() -> {
                        DoctorFee created = new DoctorFee();
                        created.setDoctorId(version.getServiceId());
                        created.setBranchId(version.getBranchId());
                        created.setAppointmentTypeId(version.getAppointmentTypeId());
                        created.setEffectiveTo(null);
                        return created;
                    });
            fee.setFee(version.getPrice());
            fee.setCurrencyCode(version.getCurrencyCode());
            fee.setEffectiveFrom(version.getEffectiveFrom());
            fee.setStatus("ACTIVE");
            fee.setCreatedAt(fee.getCreatedAt() == null ? now : fee.getCreatedAt());
            fee.setUpdatedAt(now);
            doctorFeeRepository.save(fee);
        }
    }

    // ----------------------------------------------------------------- Helpers

    private UUID requireOwnerAndOrg() {
        authorization.requireRole("HOSPITAL_OWNER");
        return authorization.requireOrganizationId();
    }

    private String normalizeKind(String kind) {
        if (kind == null || kind.isBlank()) {
            throw new BusinessValidationException("PRICING_INVALID_KIND", "serviceKind is required");
        }
        String normalized = kind.trim().toUpperCase(Locale.ROOT);
        if (!KINDS.contains(normalized)) {
            throw new BusinessValidationException("PRICING_INVALID_KIND",
                    "serviceKind must be one of " + KINDS);
        }
        return normalized;
    }

    private UUID requireBranch(UUID organizationId, UUID branchId) {
        if (branchId == null) {
            throw new BusinessValidationException("PRICING_BRANCH_REQUIRED",
                    "branchId is required for doctor consultation fees");
        }
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new ResourceNotFoundException("BRANCH_NOT_FOUND", "Branch not found"));
        if (branch.getOrganization() == null
                || !organizationId.equals(branch.getOrganization().getId())) {
            throw new AuthorizationException("ORGANIZATION_ACCESS_DENIED",
                    "Branch belongs to a different organization");
        }
        return branchId;
    }

    private String currencyOf(UUID organizationId) {
        return organizationRepository.findById(organizationId)
.map(organization -> organization.getCurrencyCode())
                .orElse(null);
    }

    private Map<UUID, ServicePriceVersion> activeVersionIndex(UUID organizationId, String kind, UUID branchId) {
        Map<UUID, ServicePriceVersion> index = new HashMap<>();
        for (ServicePriceVersion version : versionRepository.findVersions(
                organizationId, kind, null, branchId, ServicePriceVersion.STATUS_ACTIVE)) {
            if (version.getAppointmentTypeId() == null) {
                index.put(version.getServiceId(), version);
            }
        }
        return index;
    }

    /**
     * Resolves [serviceName, serviceCode] for a version's service, used in
     * version listings.
     */
    private String[] resolveServiceName(String kind, UUID serviceId) {
        if (ServicePriceVersion.KIND_LAB_TEST.equals(kind)) {
            return labTestMasterRepository.findById(serviceId)
                    .map(t -> new String[]{t.getName(), t.getCode()})
                    .orElse(new String[]{null, null});
        }
        if (ServicePriceVersion.KIND_RADIOLOGY_PROCEDURE.equals(kind)) {
            return radiologyProcedureRepository.findById(serviceId)
                    .map(p -> new String[]{p.getName(), p.getCode()})
                    .orElse(new String[]{null, null});
        }
        return doctorProfileRepository.findById(serviceId)
                .flatMap(d -> d.getUserId() == null
                        ? java.util.Optional.empty()
                        : userRepository.findById(d.getUserId()))
                .map(u -> new String[]{
                        ((u.getFirstName() == null ? "" : u.getFirstName()) + " "
                                + (u.getLastName() == null ? "" : u.getLastName())).trim(),
                        doctorProfileRepository.findById(serviceId)
.map(doctorProfile -> doctorProfile.getMedicalRegistrationNumber()).orElse(null)})
                .orElse(new String[]{null, null});
    }

    private ServicePriceVersionResponse toResponse(ServicePriceVersion version, String serviceName,
                                                   String serviceCode, String branchName) {
        return new ServicePriceVersionResponse(
                version.getId(),
                version.getServiceKind(),
                version.getServiceId(),
                serviceName,
                serviceCode,
                version.getBranchId(),
                branchName,
                version.getAppointmentTypeId(),
                version.getPreviousPrice(),
                version.getPrice(),
                version.getCurrencyCode(),
                version.getStatus(),
                version.getEffectiveFrom(),
                version.getEffectiveTo(),
                version.getChangeReason(),
                version.getCreatedBy(),
                version.getCreatedAt());
    }
}
