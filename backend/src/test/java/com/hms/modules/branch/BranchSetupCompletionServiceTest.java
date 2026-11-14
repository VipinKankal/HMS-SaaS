package com.hms.modules.branch;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.test.util.ReflectionTestUtils;
import com.hms.modules.branch.service.BranchSetupCompletionService;
import com.hms.modules.branch.entity.Branch;
import com.hms.modules.branch.entity.BranchSetting;
import com.hms.modules.branch.repository.*;
import com.hms.modules.organization.entity.Organization;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.modules.onboarding.repository.BranchOnboardingRepository;
import com.hms.roles.superadmin.plans.repository.PlanRepository;
import com.hms.modules.user.repository.UserBranchRepository;
import com.hms.security.AuthorizationService;
import static org.mockito.Mockito.*;
import static org.assertj.core.api.Assertions.*;

class BranchSetupCompletionServiceTest {
    final BranchRepository branches=mock(BranchRepository.class);
    final BranchSettingRepository settings=mock(BranchSettingRepository.class);
    final OrganizationRepository organizations=mock(OrganizationRepository.class);
    final BranchOnboardingRepository onboarding=mock(BranchOnboardingRepository.class);
    final PlanRepository plans=mock(PlanRepository.class);
    final UserBranchRepository assignments=mock(UserBranchRepository.class);
    final AuthorizationService auth=mock(AuthorizationService.class);
    final BranchSetupCompletionService service=new BranchSetupCompletionService(branches,settings,organizations,onboarding,plans,assignments,auth);
    final UUID id=UUID.randomUUID(), orgId=UUID.randomUUID();
    final Branch branch=new Branch();
    @BeforeEach void setup() {
        Organization org=new Organization(); ReflectionTestUtils.setField(org,"id",orgId);org.setStatus("ACTIVE");
        ReflectionTestUtils.setField(branch,"id",id);
        branch.setOrganization(org);branch.setName("Main");branch.setMainBranch(true);
        branch.setAddressLine1("Street");branch.setCity("City");branch.setState("State");branch.setPostalCode("123456");
        branch.setCode("MAIN");branch.setPhone("1234567890");branch.setEmail("admin@example.test");
        branch.setSetupStatus(Branch.SETUP_PENDING);
        when(branches.findById(id)).thenReturn(Optional.of(branch));
        when(branches.findByOrganizationIdOrderByNameAsc(orgId)).thenReturn(List.of(branch));
        when(organizations.findById(orgId)).thenReturn(Optional.of(org));
        when(settings.findByBranchId(id)).thenReturn(Optional.of(new BranchSetting()));
        when(onboarding.findFirstByBranchIdAndStatusNotOrderByCreatedAtDesc(id,"CANCELLED")).thenReturn(Optional.empty());
        when(auth.hasRole("SUPER_ADMIN")).thenReturn(true);
    }
    @Test void returnsFiveCanonicalStepsAndFailsClosedWithoutProviderEvidence() {
        var s=service.get(id);
        assertThat(s.steps()).extracting(BranchSetupCompletionService.Step::label).containsExactlyElementsOf(BranchSetupCompletionService.LABELS);
        assertThat(s.unmetRequirements()).contains("EXACT_INVITATION_PROVIDER_EVIDENCE_UNAVAILABLE");
        assertThat(s.deliveryState()).isEqualTo("NOT_VERIFIED");
        assertThat(service.complete(id,s.expectedRevision(),"key").setupStatus()).isEqualTo("SETUP_PENDING");
        verify(branches,never()).save(any());
    }
    @Test void staleRevisionDoesNotMutateBranch() {
        assertThatThrownBy(()->service.complete(id,"old","key")).hasMessageContaining("Reload");
        verify(branches,never()).save(any());
    }
    @Test void completedReplayPreservesStatusWithoutSideEffects() {
        branch.setSetupStatus(Branch.SETUP_COMPLETED);var s=service.get(id);
        assertThat(service.complete(id,s.expectedRevision(),"key").setupStatus()).isEqualTo("SETUP_COMPLETED");
        verify(branches,never()).save(any());
    }
    @Test void ownerWithoutExplicitAssignmentIsDeniedEvenWithinOrganization() {
        when(auth.hasRole("SUPER_ADMIN")).thenReturn(false);
        when(assignments.findFirstByUserIdAndBranchId(null,id)).thenReturn(Optional.empty());
        assertThatThrownBy(()->service.get(id)).hasMessageContaining("assignment");
        verify(auth).requireOrganizationMatch(orgId);
    }
    @Test void invalidPersistedStatusIsDataError() {
        branch.setSetupStatus("ACTIVE");assertThatThrownBy(()->service.get(id)).hasMessageContaining("status");
    }
    @Test void additionalCannotReplaceMissingMainAndRemainsPending() {
        branch.setMainBranch(false);var s=service.get(id);
        assertThat(s.steps().getFirst().state()).isEqualTo("PENDING");
        assertThat(service.complete(id,s.expectedRevision(),"key").setupStatus()).isEqualTo("SETUP_PENDING");
    }
    @Test void invalidKeyIsRejectedBeforeAnyCompletion() {
        assertThatThrownBy(()->service.complete(id,"revision"," ")).hasMessageContaining("Idempotency-Key");
    }
    @Test void managementOnlyOwnerCanEvaluateWithoutPromotingOperationalAccess() {
        when(auth.hasRole("SUPER_ADMIN")).thenReturn(false);
        UUID owner=UUID.randomUUID();when(auth.currentUserId()).thenReturn(owner);
        var assignment=new com.hms.modules.user.entity.UserBranch();
        assignment.setUserId(owner);assignment.setBranchId(id);assignment.setOrganizationId(orgId);
        assignment.setStatus("MANAGEMENT_ONLY");
        when(assignments.findFirstByUserIdAndBranchId(owner,id)).thenReturn(Optional.of(assignment));
        assertThat(service.get(id).setupStatus()).isEqualTo("SETUP_PENDING");
        assertThat(assignment.getStatus()).isEqualTo("MANAGEMENT_ONLY");
        verify(assignments,never()).save(any());
    }
    @Test void completedReplayRechecksAssignmentAndRejectsRevokedManagement() {
        branch.setSetupStatus(Branch.SETUP_COMPLETED);var current=service.get(id);
        when(auth.hasRole("SUPER_ADMIN")).thenReturn(false);
        assertThatThrownBy(()->service.complete(id,current.expectedRevision(),"same-key"))
                .hasMessageContaining("assignment");
        verify(branches,never()).save(any());
    }
}
