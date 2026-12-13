package com.hms.modules.patientbilling;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.patientbilling.entity.PaymentMethod;
import com.hms.modules.patientbilling.repository.PaymentMethodRepository;
import com.hms.modules.patientbilling.service.PaymentMethodService;
import com.hms.security.AuthorizationService;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class PaymentMethodServiceSecurityTest {
    private final PaymentMethodRepository repository = mock(PaymentMethodRepository.class);
    private final AuthorizationService authorization = mock(AuthorizationService.class);
    private final PaymentMethodService service = new PaymentMethodService(
            repository, authorization, mock(AuditService.class));

    @Test
    void listIsScopedToCurrentHospital() {
        UUID organizationId = UUID.randomUUID();
        when(authorization.hasRole("SUPER_ADMIN")).thenReturn(false);
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        when(repository.findByOrganizationId(eq(organizationId), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of()));

        assertThat(service.list(null, 0, 20).content()).isEmpty();
        verify(repository).findByOrganizationId(eq(organizationId), any(PageRequest.class));
        verify(repository, never()).findAll(any(PageRequest.class));
    }

    @Test
    void anotherHospitalCannotReadPaymentMethodById() {
        UUID organizationId = UUID.randomUUID();
        UUID paymentMethodId = UUID.randomUUID();
        when(authorization.hasRole("SUPER_ADMIN")).thenReturn(false);
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        when(repository.findByIdAndOrganizationId(paymentMethodId, organizationId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(paymentMethodId)).isInstanceOf(ResourceNotFoundException.class);
        verify(repository).findByIdAndOrganizationId(paymentMethodId, organizationId);
        verify(repository, never()).findById(paymentMethodId);
    }

    @Test
    void superAdminPaymentMethodReadRetainsGlobalListAccess() {
        when(authorization.hasRole("SUPER_ADMIN")).thenReturn(true);
        when(repository.findAll(any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        assertThat(service.list(null, 0, 20).content()).isEmpty();
        verify(repository).findAll(any(org.springframework.data.domain.Pageable.class));
        verify(repository, never()).findByOrganizationId(any(), any());
    }

    @Test
    void provisionsDefaultPaymentMethodsForNewHospital() {
        UUID organizationId = UUID.randomUUID();
        List<PaymentMethod> savedMethods = new java.util.ArrayList<>();
        when(repository.existsByOrganizationIdAndCodeIgnoreCase(eq(organizationId), anyString()))
                .thenReturn(false);
        when(repository.saveAll(any())).thenAnswer(invocation -> {
            Iterable<PaymentMethod> methods = invocation.getArgument(0);
            methods.forEach(savedMethods::add);
            return savedMethods;
        });

        service.ensureDefaultMethods(organizationId);

        List<String> savedCodes = new java.util.ArrayList<>();
        savedMethods.forEach(method -> savedCodes.add(method.getCode()));
        assertThat(savedCodes).containsExactly("CASH", "UPI", "CARD", "BANK_TRANSFER");
        assertThat(savedMethods).allSatisfy(method -> {
            assertThat(method.getOrganizationId()).isEqualTo(organizationId);
            assertThat(method.getStatus()).isEqualTo("ACTIVE");
        });
    }
}
