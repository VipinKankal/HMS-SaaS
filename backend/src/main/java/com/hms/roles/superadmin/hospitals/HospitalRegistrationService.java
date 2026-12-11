package com.hms.roles.superadmin.hospitals;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.code.DisplayCodeService;
import com.hms.common.exception.ConflictException;
import com.hms.common.idempotency.IdempotencyService;
import com.hms.modules.notification.event.NotificationEvent;
import com.hms.modules.notification.event.NotificationEventPublisher;
import com.hms.modules.organization.entity.Organization;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.modules.patientbilling.service.PaymentMethodService;
import com.hms.modules.timeline.entity.HospitalRegistrationStep;
import com.hms.modules.timeline.repository.HospitalRegistrationStepRepository;
import com.hms.modules.timeline.service.TimelineService;
import com.hms.modules.hospitalurl.service.HospitalUrlService;
import com.hms.modules.auth.service.TenantUrlBuilder;
import com.hms.roles.superadmin.hospitals.dto.HospitalRegistrationRequest;
import com.hms.roles.superadmin.hospitals.dto.HospitalRegistrationResponse;
import com.hms.security.AuthorizationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;

@Service
public class HospitalRegistrationService {
    private static final Logger log = LoggerFactory.getLogger(HospitalRegistrationService.class);
    private static final String EVENT_TEMPLATE = "HOSPITAL_REGISTRATION_SUCCESS";
    private static final String EVENT_CHANNEL = "EMAIL";
    private static final String EVENT_TITLE = "Hospital Registration Successful";

    private final AuthorizationService authorization;
    private final IdempotencyService idempotency;
    private final OrganizationRepository organizations;
    private final PaymentMethodService paymentMethods;
    private final DisplayCodeService displayCodes;
    private final AuditService audit;
    private final NotificationEventPublisher notificationPublisher;
    private final HospitalRegistrationStepRepository registrationSteps;
    private final TimelineService timelineService;
    private final HospitalUrlService hospitalUrls;
    private final TenantUrlBuilder tenantUrls;

    public HospitalRegistrationService(AuthorizationService authorization, IdempotencyService idempotency,
            OrganizationRepository organizations, PaymentMethodService paymentMethods, DisplayCodeService displayCodes,
            AuditService audit, NotificationEventPublisher notificationPublisher,
            HospitalRegistrationStepRepository registrationSteps, TimelineService timelineService,
            HospitalUrlService hospitalUrls, TenantUrlBuilder tenantUrls) {
        this.authorization = authorization; this.idempotency = idempotency; this.organizations = organizations;
        this.paymentMethods = paymentMethods;
        this.displayCodes = displayCodes; this.audit = audit;
        this.notificationPublisher = notificationPublisher;
        this.registrationSteps = registrationSteps;
        this.timelineService = timelineService;
        this.hospitalUrls = hospitalUrls; this.tenantUrls = tenantUrls;
    }

    public HospitalRegistrationResponse register(String key, HospitalRegistrationRequest request) {
        authorization.requireRole("SUPER_ADMIN");
        return idempotency.executePlatform(key, "HOSPITAL_REGISTRATION", request,
                HospitalRegistrationResponse.class, () -> registerTransactional(request));
    }

    @Transactional
    protected HospitalRegistrationResponse registerTransactional(HospitalRegistrationRequest request) {
        String email = request.officialEmail().trim().toLowerCase(java.util.Locale.ROOT);
        if (organizations.existsByEmailIgnoreCase(email))
            throw new ConflictException("HOSPITAL_EMAIL_ALREADY_EXISTS", "A hospital with this official email already exists");
        Organization organization = new Organization();
        organization.setName(request.hospitalName().trim());
        organization.setLegalName(request.hospitalName().trim());
        organization.setCode(displayCodes.next("hospital_code_seq", "HSP-"));
        organization.setEmail(email);
        organization.setPhone(request.contactNumber().trim());
        organization.setWebsite(blankToNull(request.website()));
        organization.setAddressLine1(request.address().trim());
        organization.setCity(request.city().trim()); organization.setState(request.state().trim());
        organization.setCountry(blankToDefault(request.country(), "India")); organization.setPostalCode(request.pinCode().trim());
        organization.setTimezone("Asia/Kolkata"); organization.setCurrencyCode("INR"); organization.setStatus("ACTIVE");
        organization.setRegistrationStatus(Organization.REGISTRATION_COMPLETED);
        organization.setHospitalSetupStatus(Organization.SETUP_PENDING);
        organization.setHospitalType(request.hospitalType().trim()); organization.setEstablishedYear(request.establishedYear());
        organization.setGstin(blankToNull(request.gstin())); organization.setRegistrationNumber(blankToNull(request.licenseNumber()));
        organization.setOwnerName(request.ownerName().trim()); organization.setOwnerEmail(request.ownerEmail().trim().toLowerCase(java.util.Locale.ROOT));
        organization.setOwnerMobile(blankToNull(request.ownerMobile())); organization.setRegistrationNotes(blankToNull(request.notes()));
        organization.setSlug(com.hms.modules.organization.service.OrganizationService.slugify(request.hospitalName()));
        if (organizations.existsBySlug(organization.getSlug())) throw new ConflictException("HOSPITAL_SLUG_ALREADY_EXISTS", "A hospital with this name already exists");
        Organization saved = organizations.save(organization);
        paymentMethods.ensureDefaultMethods(saved.getId());
        String reservedHospitalUrl = tenantUrls.loginUrl(saved.getSlug());
        hospitalUrls.reserveUrl(saved.getId(), saved.getSlug(), reservedHospitalUrl);
        if (audit != null) audit.record(AuditService.AuditEntry.of("ORGANIZATION", "HOSPITAL_REGISTERED", "Organization", saved.getId()));

        if (registrationSteps != null && !registrationSteps.existsByOrganizationId(saved.getId())) {
            Instant now = Instant.now();
            HospitalRegistrationStep step1 = new HospitalRegistrationStep();
            step1.setOrganizationId(saved.getId()); step1.setStepNumber(1); step1.setStepName("Hospital Master");
            step1.setStatus("COMPLETED"); step1.setCompletedAt(now);
            registrationSteps.save(step1);

            HospitalRegistrationStep step2 = new HospitalRegistrationStep();
            step2.setOrganizationId(saved.getId()); step2.setStepNumber(2); step2.setStepName("Hospital ID & Code");
            step2.setStatus("COMPLETED"); step2.setCompletedAt(now);
            registrationSteps.save(step2);

            HospitalRegistrationStep step3 = new HospitalRegistrationStep();
            step3.setOrganizationId(saved.getId()); step3.setStepNumber(3); step3.setStepName("Owner Registration");
            step3.setStatus("COMPLETED"); step3.setCompletedAt(now);
            registrationSteps.save(step3);

            HospitalRegistrationStep step4 = new HospitalRegistrationStep();
            step4.setOrganizationId(saved.getId()); step4.setStepNumber(4); step4.setStepName("URL Reservation");
            step4.setStatus("COMPLETED"); step4.setCompletedAt(now);
            registrationSteps.save(step4);

            HospitalRegistrationStep step5 = new HospitalRegistrationStep();
            step5.setOrganizationId(saved.getId()); step5.setStepNumber(5); step5.setStepName("Registration Submission");
            step5.setStatus("COMPLETED"); step5.setCompletedAt(now);
            registrationSteps.save(step5);
        }

        if (timelineService != null) {
            timelineService.recordUnifiedAudit(
                java.util.UUID.randomUUID(), saved.getId(), null, null,
                "SUPER_ADMIN", "HOSPITAL_REGISTERED", "HOSPITAL_REGISTRATION",
                "Organization", saved.getId(), null,
                "{\"name\":\"" + saved.getName() + "\",\"code\":\"" + saved.getCode() + "\"}",
                "SUCCESS"
            );
        }

        String ownerEmail = organization.getOwnerEmail();
        if (ownerEmail != null && !ownerEmail.isBlank()) {
            try {
                Instant now = Instant.now();
                notificationPublisher.publish(new NotificationEvent(
                        saved.getId(), null, null, null,
                        EVENT_TEMPLATE, EVENT_CHANNEL, ownerEmail, EVENT_TEMPLATE,
                        Map.of("hospitalName", saved.getName(), "hospitalCode", saved.getCode(),
                                "hospitalId", saved.getId().toString(), "ownerName", organization.getOwnerName(),
                                "accountRole", "HOSPITAL_OWNER", "registrationStatus", "COMPLETED",
                                "setupStatus", Organization.SETUP_PENDING),
                        EVENT_TITLE,
                        "Your hospital \"" + saved.getName() + "\" (Hospital Code: " + saved.getCode()
                                + ") has been registered successfully.\n\nRegistration status: REGISTERED\nSetup status: SETUP_PENDING.\n\n"
                                + "Proceed to register your Main Branch and invite a Hospital Admin to complete branch setup.\n\n"
                                + "This email confirms your hospital registration only; no account activation is required at this stage.\n\n"
                                + "Thank you,\nHMS SaaS",
                        now.plusSeconds(5)));
            } catch (Exception exception) {
                log.warn("Failed to enqueue hospital registration success email for hospital {}; registration is not rolled back", saved.getId(), exception);
            }
        }

        return new HospitalRegistrationResponse(saved.getId(), saved.getName(), saved.getCode(), "REGISTERED", "SETUP_PENDING",
                saved.getCreatedAt(), reservedHospitalUrl);
    }

    private static String blankToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private static String blankToDefault(String value, String fallback) { return value == null || value.isBlank() ? fallback : value.trim(); }
}
