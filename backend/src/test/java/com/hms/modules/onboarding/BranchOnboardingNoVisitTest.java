package com.hms.modules.onboarding;

import com.hms.modules.onboarding.entity.BranchOnboarding;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BranchOnboardingNoVisitTest {
    @Test
    void submittedNoVisitSuperAdminBranchUnlocksInvitationAndKeepsItOpenAfterInvite() {
        BranchOnboarding onboarding = new BranchOnboarding();
        onboarding.setRequestSource("SUPER_ADMIN_ONBOARDING");
        onboarding.setStatus(BranchOnboarding.STATUS_SUBMITTED);
        onboarding.setVisitRequired(false);
        onboarding.setVisitStatus("NOT_REQUIRED");
        onboarding.setClientInterestStatus("INTERESTED");
        onboarding.setOnboardingStatus("IN_PROGRESS");

        assertThat(onboarding.isInvitationUnlocked()).isTrue();
        onboarding.setStatus(BranchOnboarding.STATUS_INVITED);
        assertThat(onboarding.isInvitationUnlocked()).isTrue();
    }

    @Test
    void otherPendingBranchesStillRequireApproval() {
        BranchOnboarding onboarding = new BranchOnboarding();
        onboarding.setRequestSource("HOSPITAL_OWNER");
        onboarding.setStatus(BranchOnboarding.STATUS_PENDING_APPROVAL);
        onboarding.setVisitRequired(false);
        onboarding.setVisitStatus("NOT_REQUIRED");
        onboarding.setClientInterestStatus("INTERESTED");
        onboarding.setOnboardingStatus("IN_PROGRESS");

        assertThat(onboarding.isInvitationUnlocked()).isFalse();
    }
}
