package com.hms.modules.subscription;

import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.subscription.entity.Subscription;
import com.hms.modules.subscription.repository.SubscriptionRepository;
import com.hms.modules.subscription.service.OwnerSubscriptionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OwnerSubscriptionServiceTest {

    @Mock
    private AuthorizationService authorization;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    private OwnerSubscriptionService service() {
        return new OwnerSubscriptionService(authorization, subscriptionRepository);
    }

    @Test
    void renewRejectsNonOwner() {
        org.mockito.Mockito.doThrow(new AuthorizationException("ACCESS_DENIED", "Missing required role: SUPER_ADMIN"))
                .when(authorization).requireRole("SUPER_ADMIN");

        assertThatThrownBy(() -> service().renew(UUID.randomUUID()))
                .isInstanceOf(AuthorizationException.class)
                .satisfies(e -> assertThat(((AuthorizationException) e).getCode()).isEqualTo("ACCESS_DENIED"));

        verify(authorization, never()).requireOrganizationId();
    }

    @Test
    void renewRejectsMissingOrganizationContext() {
        org.mockito.Mockito.doThrow(new AuthorizationException("ORGANIZATION_CONTEXT_REQUIRED", "No organization context is available"))
                .when(authorization).requireOrganizationId();

        assertThatThrownBy(() -> service().renew(UUID.randomUUID()))
                .isInstanceOf(AuthorizationException.class)
                .satisfies(e -> assertThat(((AuthorizationException) e).getCode()).isEqualTo("ORGANIZATION_CONTEXT_REQUIRED"));
    }

    @Test
    void renewThrowsWhenSubscriptionNotFound() {
        UUID organizationId = UUID.randomUUID();
        UUID subscriptionId = UUID.randomUUID();
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        when(subscriptionRepository.findById(subscriptionId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service().renew(subscriptionId))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(e -> assertThat(((ResourceNotFoundException) e).getCode()).isEqualTo("SUBSCRIPTION_NOT_FOUND"));
    }

    @Test
    void renewRejectsSubscriptionBelongingToAnotherOrganization() {
        UUID callerOrganization = UUID.randomUUID();
        UUID subscriptionOrganization = UUID.randomUUID();
        when(authorization.requireOrganizationId()).thenReturn(callerOrganization);

        Subscription subscription = new Subscription();
        subscription.setId(UUID.randomUUID());
        subscription.setOrganizationId(subscriptionOrganization);
        subscription.setStatus("ACTIVE");
        when(subscriptionRepository.findById(subscription.getId())).thenReturn(Optional.of(subscription));

        assertThatThrownBy(() -> service().renew(subscription.getId()))
                .isInstanceOf(AuthorizationException.class)
                .satisfies(e -> assertThat(((AuthorizationException) e).getCode()).isEqualTo("ORGANIZATION_ACCESS_DENIED"));

        verify(subscriptionRepository, never()).save(any());
    }

    @Test
    void renewRejectsNonRenewableStatus() {
        UUID organizationId = UUID.randomUUID();
        when(authorization.requireOrganizationId()).thenReturn(organizationId);

        Subscription subscription = new Subscription();
        subscription.setId(UUID.randomUUID());
        subscription.setOrganizationId(organizationId);
        subscription.setStatus("CANCELLED");
        when(subscriptionRepository.findById(subscription.getId())).thenReturn(Optional.of(subscription));

        assertThatThrownBy(() -> service().renew(subscription.getId()))
                .isInstanceOf(BusinessValidationException.class)
                .satisfies(e -> assertThat(((BusinessValidationException) e).getCode()).isEqualTo("SUBSCRIPTION_NOT_RENEWABLE"));

        verify(subscriptionRepository, never()).save(any());
    }

    @Test
    void renewRequiresPaymentConfirmationAndNeverExtendsForFree() {
        UUID organizationId = UUID.randomUUID();
        when(authorization.requireOrganizationId()).thenReturn(organizationId);

        for (String status : new String[]{"ACTIVE", "TRIAL", "EXPIRED", "PAUSED"}) {
            Subscription subscription = new Subscription();
            subscription.setId(UUID.randomUUID());
            subscription.setOrganizationId(organizationId);
            subscription.setStatus(status);
            when(subscriptionRepository.findById(subscription.getId())).thenReturn(Optional.of(subscription));

            assertThatThrownBy(() -> service().renew(subscription.getId()))
                    .isInstanceOf(BusinessValidationException.class)
                    .satisfies(e -> assertThat(((BusinessValidationException) e).getCode())
                            .isEqualTo("PAYMENT_CONFIRMATION_REQUIRED"));

            verify(subscriptionRepository, never()).save(any());
        }
    }
}
