package com.hms.modules.saasbilling;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.opd.service.NumberingService;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.modules.saasbilling.dto.request.SaasInvoiceCreateRequest;
import com.hms.modules.saasbilling.dto.request.SaasInvoiceItemRequest;
import com.hms.modules.saasbilling.dto.response.SaasInvoiceResponse;
import com.hms.modules.saasbilling.entity.SaasInvoice;
import com.hms.modules.saasbilling.repository.SaasCouponRepository;
import com.hms.modules.saasbilling.repository.SaasCouponUsageRepository;
import com.hms.modules.saasbilling.repository.SaasDiscountRepository;
import com.hms.modules.saasbilling.repository.SaasInvoiceItemRepository;
import com.hms.modules.saasbilling.repository.SaasInvoiceRepository;
import com.hms.modules.saasbilling.repository.SaasTaxRecordRepository;
import com.hms.modules.saasbilling.service.SaasInvoiceService;
import com.hms.modules.audit.service.AuditService;
import com.hms.security.AuthenticatedUser;
import com.hms.security.AuthorizationService;

@ExtendWith(MockitoExtension.class)
class SaasInvoiceServiceTest {

    @Mock
    private SaasInvoiceRepository repository;

    @Mock
    private SaasCouponRepository couponRepository;

    @Mock
    private SaasCouponUsageRepository couponUsageRepository;

    @Mock
    private SaasDiscountRepository discountRepository;

    @Mock
    private SaasInvoiceItemRepository itemRepository;

    @Mock
    private SaasTaxRecordRepository taxRecordRepository;

    @Mock
    private AuthorizationService authorizationService;

    @Mock
    private NumberingService numberingService;

    @Mock
    private AuditService auditService;

    @Mock
    private OrganizationRepository organizationRepository;

    @InjectMocks
    private SaasInvoiceService service;

    @Test
    void createPersistsInvoice() throws Exception {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID invoiceId = UUID.randomUUID();
        stubSuperAdmin(organizationId, branchId);
        when(numberingService.next("SAAS_INVOICE", organizationId, null, "SINV-")).thenReturn("SINV-000001");
        savedInvoice(invoiceId);

        SaasInvoiceCreateRequest request = new SaasInvoiceCreateRequest(
                organizationId, branchId, null, null, null,
                "PERCENTAGE", null, new BigDecimal("10"), null, null, null, null,
                List.of(new SaasInvoiceItemRequest(null, "Plan A", new BigDecimal("1"), new BigDecimal("1000.0000"))));

        SaasInvoiceResponse response = service.create(request);

        assertThat(response.id()).isEqualTo(invoiceId);
        assertThat(response.invoiceNumber()).isEqualTo("SINV-000001");
        assertThat(response.status()).isEqualTo("DRAFT");
    }

    @Test
    void getThrowsWhenInvoiceNotFound() {
        UUID invoiceId = UUID.randomUUID();
        when(repository.findById(invoiceId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(invoiceId))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("SAAS_INVOICE_NOT_FOUND"));
    }

    private void savedInvoice(UUID id) {
        when(repository.save(any(SaasInvoice.class))).thenAnswer(invocation -> {
            SaasInvoice entity = invocation.getArgument(0);
            entity.setId(id);
            return entity;
        });
    }

    private void stubSuperAdmin(UUID organizationId, UUID branchId) {
        AuthenticatedUser user = new AuthenticatedUser(UUID.randomUUID(), organizationId, branchId,
                Set.of("SUPER_ADMIN"), Set.of(), 1L);
        lenient().when(authorizationService.currentUser()).thenReturn(user);
        if (organizationId != null) {
            lenient().when(organizationRepository.findById(organizationId))
                    .thenReturn(Optional
                            .of(org.mockito.Mockito.mock(com.hms.modules.organization.entity.Organization.class)));
        }
    }
}