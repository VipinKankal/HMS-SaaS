package com.hms.modules.saasbilling;

import com.hms.modules.saasbilling.policy.SaasInvoiceStatusTransitionPolicy;


import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.security.AuthenticatedUser;
import com.hms.security.AuthorizationService;
import com.hms.modules.opd.service.NumberingService;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.modules.saasbilling.dto.request.SaasInvoiceCreateRequest;
import com.hms.modules.saasbilling.dto.request.SaasInvoiceItemRequest;
import com.hms.modules.saasbilling.dto.response.SaasInvoiceResponse;
import com.hms.modules.saasbilling.entity.SaasCoupon;
import com.hms.modules.saasbilling.entity.SaasCouponUsage;
import com.hms.modules.saasbilling.entity.SaasDiscount;
import com.hms.modules.saasbilling.entity.SaasInvoice;
import com.hms.modules.saasbilling.entity.SaasTaxRecord;
import com.hms.modules.saasbilling.repository.SaasCouponRepository;
import com.hms.modules.saasbilling.repository.SaasCouponUsageRepository;
import com.hms.modules.saasbilling.repository.SaasDiscountRepository;
import com.hms.modules.saasbilling.repository.SaasInvoiceItemRepository;
import com.hms.modules.saasbilling.repository.SaasInvoiceRepository;
import com.hms.modules.saasbilling.repository.SaasTaxRecordRepository;
import com.hms.modules.saasbilling.service.SaasInvoiceService;
@ExtendWith(MockitoExtension.class)
class SaasInvoiceServiceTest {

    @Mock
    private SaasInvoiceRepository repository;
    @Mock
    private SaasInvoiceItemRepository itemRepository;
    @Mock
    private SaasDiscountRepository discountRepository;
    @Mock
    private SaasTaxRecordRepository taxRecordRepository;
    @Mock
    private SaasCouponRepository couponRepository;
    @Mock
    private SaasCouponUsageRepository couponUsageRepository;
    @Mock
    private OrganizationRepository organizationRepository;
    @Mock
    private SaasInvoiceStatusTransitionPolicy transitionPolicy;
    @Mock
    private NumberingService numberingService;
    @Mock
    private AuthorizationService authorizationService;
    @Mock
    private AuditService auditService;

    @InjectMocks
    private SaasInvoiceService service;

    private AtomicReference<SaasInvoice> savedInvoice(UUID uuid) {
        AtomicReference<SaasInvoice> ref = new AtomicReference<>();
        when(repository.save(any(SaasInvoice.class))).thenAnswer(invocation -> {
            SaasInvoice invoice = invocation.getArgument(0);
            if (invoice.getId() == null) {
                invoice.setId(uuid);
            }
            ref.set(invoice);
            return invoice;
        });
        lenient().when(itemRepository.findBySaasInvoiceId(uuid)).thenReturn(List.of());
        lenient().when(discountRepository.findBySaasInvoiceId(uuid)).thenReturn(List.of());
        lenient().when(taxRecordRepository.findBySaasInvoiceId(uuid)).thenReturn(List.of());
        return ref;
    }

    private void stubSuperAdmin(UUID companyId, UUID organizationId, UUID branchId) {
        AuthenticatedUser user = new AuthenticatedUser(UUID.randomUUID(), companyId, organizationId, branchId,
                Set.of("SUPER_ADMIN"), Set.of(), 1L);
        when(authorizationService.currentUser()).thenReturn(user);
        if (organizationId != null) {
            lenient().when(organizationRepository.findByIdAndCompanyId(organizationId, companyId))
                    .thenReturn(Optional.of(org.mockito.Mockito.mock(com.hms.modules.organization.entity.Organization.class)));
        }
    }

    private static SaasInvoiceCreateRequest request(UUID companyId, UUID organizationId, UUID branchId,
                                                    String discountType, BigDecimal discountPercentage,
                                                    BigDecimal discountAmount, BigDecimal taxRate,
                                                    String couponCode) {
        return new SaasInvoiceCreateRequest(companyId, organizationId, branchId, null, null, couponCode,
                discountType, null, discountPercentage, discountAmount, taxRate, "GST", "GST",
                List.of(new SaasInvoiceItemRequest(null, "Plan A", new BigDecimal("1"),
                        new BigDecimal("1000.0000"))));
    }

    @Test
    void createComputesTotalsWithoutDiscountOrTax() {
        UUID companyId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID invoiceId = UUID.randomUUID();
        stubSuperAdmin(companyId, organizationId, branchId);
        when(numberingService.next("SAAS_INVOICE", organizationId, null, "SINV-")).thenReturn("SINV-000001");
        AtomicReference<SaasInvoice> saved = savedInvoice(invoiceId);

        SaasInvoiceResponse response = service.create(request(companyId, organizationId, branchId,
                null, null, null, null, null));

        SaasInvoice invoice = saved.get();
        assertThat(invoice.getStatus()).isEqualTo("DRAFT");
        assertThat(invoice.getInvoiceNumber()).isEqualTo("SINV-000001");
        assertThat(invoice.getSubtotal()).isEqualByComparingTo("1000.0000");
        assertThat(invoice.getDiscountAmount()).isEqualByComparingTo("0");
        assertThat(invoice.getTaxableAmount()).isEqualByComparingTo("1000.0000");
        assertThat(invoice.getTaxAmount()).isEqualByComparingTo("0");
        assertThat(invoice.getGrandTotal()).isEqualByComparingTo("1000");
        assertThat(invoice.getOutstandingAmount()).isEqualByComparingTo("1000");
        assertThat(invoice.getPaidAmount()).isEqualByComparingTo("0");
        assertThat(response.invoiceNumber()).isEqualTo("SINV-000001");
        verify(itemRepository).saveAll(any());
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void createAppliesPercentageDiscountAndTax() {
        UUID companyId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID invoiceId = UUID.randomUUID();
        stubSuperAdmin(companyId, organizationId, branchId);
        when(numberingService.next("SAAS_INVOICE", organizationId, null, "SINV-")).thenReturn("SINV-000002");
        AtomicReference<SaasInvoice> saved = savedInvoice(invoiceId);

        SaasInvoiceResponse response = service.create(request(companyId, organizationId, branchId,
                "PERCENTAGE", new BigDecimal("10"), null, new BigDecimal("5"), null));

        SaasInvoice invoice = saved.get();
        assertThat(response.grandTotal()).isEqualByComparingTo("945");
        assertThat(invoice.getDiscountAmount()).isEqualByComparingTo("100.0000");
        assertThat(invoice.getTaxableAmount()).isEqualByComparingTo("900.0000");
        assertThat(invoice.getTaxAmount()).isEqualByComparingTo("45.0000");

        ArgumentCaptor<List<SaasTaxRecord>> taxesCaptor = ArgumentCaptor.captor();
        verify(taxRecordRepository).saveAll(taxesCaptor.capture());
        SaasTaxRecord taxRecord = taxesCaptor.getValue().get(0);
        assertThat(taxRecord.getTaxCode()).isEqualTo("GST");
        assertThat(taxRecord.getRate()).isEqualByComparingTo("5");
        assertThat(taxRecord.getTaxableAmount()).isEqualByComparingTo("900.0000");
        assertThat(taxRecord.getTaxAmount()).isEqualByComparingTo("45.0000");
        verify(discountRepository).save(any(SaasDiscount.class));
    }

    @Test
    void createAppliesCouponDiscountCappedAtMaxAmount() {
        UUID companyId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID invoiceId = UUID.randomUUID();
        stubSuperAdmin(companyId, organizationId, branchId);
        when(numberingService.next("SAAS_INVOICE", organizationId, null, "SINV-")).thenReturn("SINV-000003");

        SaasCoupon coupon = new SaasCoupon();
        coupon.setId(UUID.randomUUID());
        coupon.setCompanyId(companyId);
        coupon.setCode("SAVE10");
        coupon.setDiscountType("PERCENTAGE");
        coupon.setDiscountValue(new BigDecimal("10"));
        coupon.setMaxDiscountAmount(new BigDecimal("50.0000"));
        coupon.setStatus("ACTIVE");
        when(couponRepository.findByCompanyIdAndCode(companyId, "SAVE10")).thenReturn(Optional.of(coupon));

        AtomicReference<SaasInvoice> saved = savedInvoice(invoiceId);

        service.create(request(companyId, organizationId, branchId, null, null, null, null, "SAVE10"));

        SaasInvoice invoice = saved.get();
        assertThat(invoice.getDiscountAmount()).isEqualByComparingTo("50.0000");
        assertThat(invoice.getTaxableAmount()).isEqualByComparingTo("950.0000");
        verify(couponUsageRepository).save(any(SaasCouponUsage.class));
    }

    @Test
    void createThrowsWhenDiscountExceedsSubtotal() {
        UUID companyId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        stubSuperAdmin(companyId, organizationId, UUID.randomUUID());

        SaasInvoiceCreateRequest request = request(companyId, organizationId, null,
                "FIXED", null, new BigDecimal("5000"), null, null);

        assertThatThrownBy(() -> service.create(request)).isInstanceOf(ConflictException.class);
        verify(repository, never()).save(any(SaasInvoice.class));
    }

    @Test
    void issueTransitionsDraftToIssued() {
        UUID companyId = UUID.randomUUID();
        UUID invoiceId = UUID.randomUUID();
        stubSuperAdmin(companyId, UUID.randomUUID(), UUID.randomUUID());
        SaasInvoice invoice = new SaasInvoice();
        invoice.setId(invoiceId);
        invoice.setCompanyId(companyId);
        invoice.setStatus("DRAFT");
        when(repository.findForUpdate(invoiceId)).thenReturn(Optional.of(invoice));
        when(repository.save(any(SaasInvoice.class))).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(itemRepository.findBySaasInvoiceId(invoiceId)).thenReturn(List.of());
        lenient().when(discountRepository.findBySaasInvoiceId(invoiceId)).thenReturn(List.of());
        lenient().when(taxRecordRepository.findBySaasInvoiceId(invoiceId)).thenReturn(List.of());

        SaasInvoiceResponse response = service.issue(invoiceId);

        assertThat(response.status()).isEqualTo("ISSUED");
        assertThat(response.issuedAt()).isNotNull();
        verify(transitionPolicy).validate("DRAFT", "ISSUED");
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void cancelTransitionsDraftToCancelled() {
        UUID companyId = UUID.randomUUID();
        UUID invoiceId = UUID.randomUUID();
        stubSuperAdmin(companyId, UUID.randomUUID(), UUID.randomUUID());
        SaasInvoice invoice = new SaasInvoice();
        invoice.setId(invoiceId);
        invoice.setCompanyId(companyId);
        invoice.setStatus("DRAFT");
        when(repository.findForUpdate(invoiceId)).thenReturn(Optional.of(invoice));
        when(repository.save(any(SaasInvoice.class))).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(itemRepository.findBySaasInvoiceId(invoiceId)).thenReturn(List.of());
        lenient().when(discountRepository.findBySaasInvoiceId(invoiceId)).thenReturn(List.of());
        lenient().when(taxRecordRepository.findBySaasInvoiceId(invoiceId)).thenReturn(List.of());

        SaasInvoiceResponse response = service.cancel(invoiceId);

        assertThat(response.status()).isEqualTo("CANCELLED");
        verify(transitionPolicy).validate("DRAFT", "CANCELLED");
    }

    @Test
    void getThrowsForOtherCompany() {
        UUID companyId = UUID.randomUUID();
        UUID invoiceId = UUID.randomUUID();
        AuthenticatedUser companyAdmin = new AuthenticatedUser(UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), UUID.randomUUID(), Set.of("COMPANY_ADMIN"), Set.of(), 1L);
        when(authorizationService.currentUser()).thenReturn(companyAdmin);
        SaasInvoice invoice = new SaasInvoice();
        invoice.setId(invoiceId);
        invoice.setCompanyId(companyId);
        when(repository.findById(invoiceId)).thenReturn(Optional.of(invoice));

        assertThatThrownBy(() -> service.get(invoiceId))
                .isInstanceOf(com.hms.common.exception.ResourceNotFoundException.class);
    }
}
