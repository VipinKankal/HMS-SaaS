package com.hms.roles.superadmin.hospitals;

import com.hms.modules.branch.dto.request.BranchRequest;
import com.hms.modules.branch.dto.response.BranchResponse;
import com.hms.modules.branch.service.BranchService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.idempotency.IdempotencyService;
import com.hms.security.PlatformAccessService;
import com.hms.modules.invitation.dto.request.HospitalOwnerInvitationRequest;
import com.hms.modules.invitation.dto.response.HospitalOwnerInvitationResponse;
import com.hms.modules.invitation.service.HospitalOwnerInvitationService;
import com.hms.modules.hospitalurl.service.HospitalUrlService;
import com.hms.modules.organization.dto.request.OrganizationRequest;
import com.hms.modules.organization.dto.response.OrganizationResponse;
import com.hms.modules.organization.service.OrganizationService;
import com.hms.roles.superadmin.hospitals.dto.HospitalProvisioningRequest;
import com.hms.roles.superadmin.hospitals.dto.ProvisioningBranchRequest;
import com.hms.roles.superadmin.hospitals.dto.HospitalProvisioningResponse;
import com.hms.modules.subscription.dto.request.SubscriptionRequest;
import com.hms.modules.subscription.service.SubscriptionService;
import com.hms.modules.onboarding.entity.BranchOnboarding;
import com.hms.modules.onboarding.repository.BranchOnboardingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Value;
import java.time.Instant;
import java.util.*;

/** A single transaction boundary for initial hospital setup. */
@Service
public class HospitalProvisioningService {
    private final PlatformAccessService access; private final IdempotencyService idempotency;
    private final OrganizationService organizations; private final BranchService branches;
    private final SubscriptionService subscriptions; private final HospitalOwnerInvitationService invitations;
    private final BranchOnboardingRepository onboardings;
    private final HospitalUrlService hospitalUrls;
    private final String hospitalLoginUrlTemplate;
    public HospitalProvisioningService(PlatformAccessService access, IdempotencyService idempotency,
            OrganizationService organizations, BranchService branches, SubscriptionService subscriptions,
            HospitalOwnerInvitationService invitations,
            BranchOnboardingRepository onboardings,
            HospitalUrlService hospitalUrls,
            @Value("${hms.tenant.login-url-template:http://{slug}.vishukankal.com/login}") String hospitalLoginUrlTemplate) {
        this.access=access; this.idempotency=idempotency; this.organizations=organizations; this.branches=branches;
        this.subscriptions=subscriptions; this.invitations=invitations;
        this.onboardings=onboardings;
        this.hospitalUrls=hospitalUrls;
        if (!hospitalLoginUrlTemplate.contains("{slug}")) throw new IllegalArgumentException("Tenant login URL template must contain {slug}");
        this.hospitalLoginUrlTemplate=hospitalLoginUrlTemplate;
    }
    public HospitalProvisioningResponse provision(String key, HospitalProvisioningRequest request) {
        access.requireSuperAdministrator();
        validate(request);
        return idempotency.executePlatform(key, "HOSPITAL_PROVISIONING", request,
                HospitalProvisioningResponse.class, () -> provisionTransactional(request));
    }
    @Transactional
    protected HospitalProvisioningResponse provisionTransactional(HospitalProvisioningRequest request) {
        OrganizationResponse organization = organizations.create(new OrganizationRequest(request.name(), request.name(),
                request.code(), null, request.email(), request.phone(), request.addressLine1(), null, request.city(), request.state(), request.country(),
                null, "UTC", "USD", "ACTIVE"));
        hospitalUrls.reserveUrl(organization.id(), organization.slug(),
                OrganizationService.loginUrl(hospitalLoginUrlTemplate, organization.slug()));
        List<BranchResponse> savedBranches = new ArrayList<>();
        for (ProvisioningBranchRequest branch : request.branches()) {
            savedBranches.add(branches.create(new BranchRequest(organization.id(), branch.name(), branch.code(), null, request.phone(), request.email(),
                    request.addressLine1(), null, request.city(), request.state(), request.country(), null, "UTC", "ACTIVE", false)));
        }
        List<UUID> subscriptionIds = new ArrayList<>();
        if ("FLOW-01".equals(request.flow())) {
            subscriptionIds.add(subscriptions.createForHospitalProvisioning(new SubscriptionRequest(organization.id(), null, request.planId(), "PENDING", Instant.now(), null, null, null, null, null)).id());
        } else {
            for (int i=0; i<savedBranches.size(); i++) {
                UUID planId=request.branches().get(i).planId();
                subscriptionIds.add(subscriptions.createForHospitalProvisioning(new SubscriptionRequest(organization.id(), savedBranches.get(i).id(), planId, "PENDING", Instant.now(), null, null, null, null, null)).id());
            }
        }
        // Provisioned branches use the existing owner onboarding/action flow. The
        // workflow marker and eligible onboarding state replace payment/approval gates;
        // the actionable notification itself is published on the owner's first login.
        Instant provisionedAt = Instant.now();
        for (int i = 0; i < savedBranches.size(); i++) {
            ProvisioningBranchRequest branchRequest = request.branches().get(i);
            UUID planId = "FLOW-01".equals(request.flow()) ? request.planId() : branchRequest.planId();
            BranchOnboarding onboarding = new BranchOnboarding();
            onboarding.setOrganizationId(organization.id());
            onboarding.setBranchId(savedBranches.get(i).id());
            onboarding.setPlanId(planId);
            onboarding.setSubscriptionId("FLOW-01".equals(request.flow()) ? subscriptionIds.get(0) : subscriptionIds.get(i));
            onboarding.setBranchNameSnapshot(savedBranches.get(i).name());
            onboarding.setStatus(BranchOnboarding.STATUS_APPROVED);
            onboarding.setReviewedAt(provisionedAt);
            onboarding.setVisitRequired(false);
            onboarding.setVisitStatus("NOT_SCHEDULED");
            onboarding.setOnboardingStatus("IN_PROGRESS");
            onboarding.setClientInterestStatus("INTERESTED");
            onboarding.setCreatedAt(provisionedAt);
            onboarding.setUpdatedAt(provisionedAt);
            onboardings.save(onboarding);
        }
        // NotificationEventListener writes the durable delivery record in this transaction and
        // dispatches it only after commit. A failed provisioning transaction therefore cannot
        // send an owner invitation; idempotent retries return before this action is repeated.
        HospitalOwnerInvitationResponse invitation = invitations.create(
                new HospitalOwnerInvitationRequest(organization.id(), request.ownerEmail(), "HOSPITAL_OWNER", null));
return new HospitalProvisioningResponse(organization.id(), savedBranches.stream().map(branch -> branch.id()).toList(),
                subscriptionIds, invitation.id(), request.flow(), "PENDING",
                OrganizationService.loginUrl(hospitalLoginUrlTemplate, organizationsSlug(organization.id())), "QUEUED");
    }
    private String organizationsSlug(UUID organizationId) { return organizations.slugFor(organizationId); }
    private static void validate(HospitalProvisioningRequest request) {
        if (!Set.of("FLOW-01", "FLOW-02").contains(request.flow())) throw new BusinessValidationException("PROVISIONING_FLOW_INVALID", "flow must be FLOW-01 or FLOW-02");
        if ("FLOW-01".equals(request.flow()) && (request.planId()==null || request.branches().size()!=1))
            throw new BusinessValidationException("PROVISIONING_FLOW_INVALID", "FLOW-01 requires one branch and one organization plan");
        if ("FLOW-02".equals(request.flow()) && request.branches().stream().anyMatch(branch -> branch.planId()==null))
            throw new BusinessValidationException("PROVISIONING_PLAN_REQUIRED", "Every FLOW-02 branch requires a plan");
        Set<String> codes=new HashSet<>();
        for (ProvisioningBranchRequest branch: request.branches())
            if (branch.code() != null && !branch.code().isBlank() && !codes.add(branch.code().trim().toUpperCase(Locale.ROOT)))
                throw new BusinessValidationException("BRANCH_CODE_DUPLICATE", "Branch codes must be unique");
    }
}
