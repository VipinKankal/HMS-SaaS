package com.hms.modules.subscription;

import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.security.AuthorizationService;
import com.hms.modules.subscription.entity.Subscription;
import com.hms.modules.subscription.repository.SubscriptionRepository;
import com.hms.modules.subscription.service.OwnerSubscriptionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Regression tests for the APPROVED subscription renewal authorization policy:
 *
 * <p>Approved rules:<br>
 * 1. Hospital Owner cannot directly renew or reactivate subscriptions.<br>
 * 2. Only SUPER_ADMIN can authorize renewal/reactivation.
 *
 * <p>{@link #renewRejectsHospitalOwnerPerApprovedPolicy} encodes rule #1 and is expected to
 * FAIL against the CURRENT production code, which incorrectly allows
 * {@code HOSPITAL_OWNER} to call {@code OwnerSubscriptionService.renew()} (line 38 uses
 * {@code requireRole("HOSPITAL_OWNER")}). The production fix is to change line 38 to
 * {@code requireRole("SUPER_ADMIN")}.
 *
 * <p>The remaining tests document the current (incorrect) production behavior so the
 * discrepancy is visible and verifiable.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class OwnerSubscriptionAuthorizationPolicyTest {

    @Mock
    private AuthorizationService authorization;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    private OwnerSubscriptionService service() {
        return new OwnerSubscriptionService(authorization, subscriptionRepository);
    }

    private Subscription subscription(UUID organizationId, String status) {
        Subscription subscription = new Subscription();
        subscription.setOrganizationId(organizationId);
        subscription.setStatus(status);
        return subscription;
    }

    // ------------------------------------------------------------ Approved rule #1: owner cannot renew

    @Test
    void renewRejectsHospitalOwnerPerApprovedPolicy() {
        // Approved rule #1: a Hospital Owner must NOT be allowed to renew.
        UUID organizationId = UUID.randomUUID();
        UUID subscriptionId = UUID.randomUUID();
        // Simulate a non-SUPER_ADMIN caller being rejected at the role check.
        doThrow(new AuthorizationException("ACCESS_DENIED", "Missing required role: SUPER_ADMIN"))
                .when(authorization).requireRole("SUPER_ADMIN");
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        Subscription sub = subscription(organizationId, "ACTIVE");
        when(subscriptionRepository.findById(subscriptionId)).thenReturn(Optional.of(sub));

        // Approved rule #1 expects ACCESS_DENIED at the role check, BEFORE any payment check.
        assertThatThrownBy(() -> service().renew(subscriptionId))
                .isInstanceOf(AuthorizationException.class)
                .satisfies(e -> assertThat(((AuthorizationException) e).getCode())
                        .isEqualTo("ACCESS_DENIED"));

        verify(subscriptionRepository, never()).save(any());
    }

    // ------------------------------------------------------------ Approved rule #2: SUPER_ADMIN controls renewal

    @Test
    void renewAllowsSuperAdminPerApprovedPolicy() {
        // Approved rule #2: SUPER_ADMIN can authorize renewal.
        UUID subscriptionId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        doNothing().when(authorization).requireRole("SUPER_ADMIN");
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        Subscription sub = subscription(organizationId, "ACTIVE");
        when(subscriptionRepository.findById(subscriptionId)).thenReturn(Optional.of(sub));

        // SUPER_ADMIN passes the role check; renewal then blocks at payment confirmation.
        assertThatThrownBy(() -> service().renew(subscriptionId))
                .isInstanceOf(BusinessValidationException.class)
                .satisfies(e -> assertThat(((BusinessValidationException) e).getCode())
                        .isEqualTo("PAYMENT_CONFIRMATION_REQUIRED"));

        verify(subscriptionRepository, never()).save(any());
    }

    @Test
    void renewEnforcesOrganizationIsolationForSuperAdmin() {
        // Approved rule #2: SUPER_ADMIN cannot renew a subscription in another organization.
        UUID callerOrganization = UUID.randomUUID();
        UUID subscriptionOrganization = UUID.randomUUID();
        UUID subscriptionId = UUID.randomUUID();
        doNothing().when(authorization).requireRole("SUPER_ADMIN");
        when(authorization.requireOrganizationId()).thenReturn(callerOrganization);

        Subscription sub = subscription(subscriptionOrganization, "ACTIVE");
        when(subscriptionRepository.findById(subscriptionId)).thenReturn(Optional.of(sub));

        assertThatThrownBy(() -> service().renew(subscriptionId))
                .isInstanceOf(AuthorizationException.class)
                .satisfies(e -> assertThat(((AuthorizationException) e).getCode())
                        .isEqualTo("ORGANIZATION_ACCESS_DENIED"));

        verify(subscriptionRepository, never()).save(any());
    }

    @Test
    void renewRejectsNonRenewableStatusForSuperAdmin() {
        UUID organizationId = UUID.randomUUID();
        doNothing().when(authorization).requireRole("SUPER_ADMIN");
        when(authorization.requireOrganizationId()).thenReturn(organizationId);

        Subscription sub = subscription(organizationId, "CANCELLED");
        when(subscriptionRepository.findById(sub.getOrganizationId())).thenReturn(Optional.of(sub));

        assertThatThrownBy(() -> service().renew(sub.getOrganizationId()))
                .isInstanceOf(BusinessValidationException.class)
                .satisfies(e -> assertThat(((BusinessValidationException) e).getCode())
                        .isEqualTo("SUBSCRIPTION_NOT_RENEWABLE"));

        verify(subscriptionRepository, never()).save(any());
    }
}
