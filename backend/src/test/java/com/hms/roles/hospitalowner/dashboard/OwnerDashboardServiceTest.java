package com.hms.roles.hospitalowner.dashboard;

import com.hms.common.exception.AuthorizationException;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.modules.metering.repository.VisitUsageRepository;
import com.hms.modules.onboarding.repository.BranchOnboardingRepository;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.modules.saasbilling.repository.SaasInvoiceRepository;
import com.hms.modules.subscription.repository.SubscriptionRepository;
import com.hms.modules.user.repository.UserBranchRepository;
import com.hms.modules.user.repository.UserRepository;
import com.hms.roles.hospitalowner.dashboard.dto.OwnerOrganizationUpdateRequest;
import com.hms.roles.hospitalowner.dashboard.service.OwnerDashboardService;
import com.hms.roles.superadmin.plans.repository.PlanRepository;
import com.hms.security.AuthorizationService;
import com.hms.security.rbac.repository.RoleRepository;
import com.hms.security.rbac.repository.UserRoleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class OwnerDashboardServiceTest {
    @Mock private AuthorizationService authorization;
    @Mock private OrganizationRepository organizations;
    @Mock private BranchRepository branches;
    @Mock private SubscriptionRepository subscriptions;
    @Mock private PlanRepository plans;
    @Mock private VisitUsageRepository usage;
    @Mock private UserRepository users;
    @Mock private UserBranchRepository userBranches;
    @Mock private UserRoleRepository userRoles;
    @Mock private RoleRepository roles;
    @Mock private SaasInvoiceRepository invoices;
    @Mock private BranchOnboardingRepository onboarding;
    private OwnerDashboardService service;

    @BeforeEach
    void setUp() {
        service = new OwnerDashboardService(authorization, organizations, branches, subscriptions, plans, usage,
                users, userBranches, userRoles, roles, invoices, onboarding);
    }

    @Test
    void updateOrganizationRequiresHospitalOwnerBeforeLookingUpAnOrganization() {
        doThrow(new AuthorizationException("ACCESS_DENIED", "Missing required role: HOSPITAL_OWNER"))
                .when(authorization).requireRole("HOSPITAL_OWNER");

        assertThatThrownBy(() -> service.updateOrganization(new OwnerOrganizationUpdateRequest("Aarogya", "owner@example.com")))
                .isInstanceOf(AuthorizationException.class);

        verify(authorization).requireRole("HOSPITAL_OWNER");
        verifyNoInteractions(organizations);
    }
}
