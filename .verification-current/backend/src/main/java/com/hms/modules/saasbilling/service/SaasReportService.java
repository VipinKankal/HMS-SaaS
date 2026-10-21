package com.hms.modules.saasbilling.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.hms.common.exception.AuthorizationException;
import com.hms.security.AuthorizationService;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.modules.saasbilling.dto.response.SaasReportSummary;
import com.hms.modules.saasbilling.entity.SaasCoupon;
import com.hms.modules.saasbilling.entity.SaasInvoice;
import com.hms.modules.saasbilling.entity.SaasPayment;
import com.hms.modules.saasbilling.entity.SaasRefund;
import com.hms.modules.saasbilling.repository.SaasCouponRepository;
import com.hms.modules.saasbilling.repository.SaasInvoiceRepository;
import com.hms.modules.saasbilling.repository.SaasPaymentRepository;
import com.hms.modules.saasbilling.repository.SaasRefundRepository;
import com.hms.modules.subscription.entity.Subscription;
import com.hms.modules.subscription.repository.SubscriptionRepository;
/**
 * Read-only SaaS (platform revenue) reporting. These reports cover subscription/SaaS billing only
 * and must never be merged with patient revenue (spec 67). Access is restricted to SUPER_ADMIN and
 * COMPANY_ADMIN with company scoping.
 */
@Service
public class SaasReportService {

    private final SubscriptionRepository subscriptionRepository;
    private final SaasInvoiceRepository invoiceRepository;
    private final SaasPaymentRepository paymentRepository;
    private final SaasRefundRepository refundRepository;
    private final SaasCouponRepository couponRepository;
    private final OrganizationRepository organizationRepository;
    private final AuthorizationService authorizationService;

    public SaasReportService(SubscriptionRepository subscriptionRepository,
                             SaasInvoiceRepository invoiceRepository,
                             SaasPaymentRepository paymentRepository,
                             SaasRefundRepository refundRepository,
                             SaasCouponRepository couponRepository,
                             OrganizationRepository organizationRepository,
                             AuthorizationService authorizationService) {
        this.subscriptionRepository = subscriptionRepository;
        this.invoiceRepository = invoiceRepository;
        this.paymentRepository = paymentRepository;
        this.refundRepository = refundRepository;
        this.couponRepository = couponRepository;
        this.organizationRepository = organizationRepository;
        this.authorizationService = authorizationService;
    }

    @Transactional(readOnly = true)
    public SaasReportSummary subscriptions(UUID companyId) {
        UUID filterCompany = resolveCompanyFilter(companyId);
        Set<UUID> organizationIds = filterCompany == null ? null : organizationIdsForCompany(filterCompany);
        List<Subscription> subscriptions = subscriptionRepository.findAll().stream()
                .filter(s -> organizationIds == null || organizationIds.contains(s.getOrganizationId()))
                .toList();
        BigDecimal total = subscriptions.stream()
                .map(s -> s.getPriceSnapshot() == null ? BigDecimal.ZERO : s.getPriceSnapshot())
                .reduce(BigDecimal.ZERO, (left, right) -> left.add(right));
        return summary(filterCompany, subscriptions.stream().map(value -> value.getStatus()).toList(), total);
    }

    @Transactional(readOnly = true)
    public SaasReportSummary invoices(UUID companyId, String status) {
        UUID filterCompany = resolveCompanyFilter(companyId);
        String normalized = blankToNull(status);
        List<SaasInvoice> invoices = invoiceRepository.findAll().stream()
                .filter(i -> filterCompany == null || filterCompany.equals(i.getCompanyId()))
                .filter(i -> normalized == null || normalized.equals(i.getStatus()))
                .toList();
        BigDecimal total = invoices.stream()
                .map(i -> i.getGrandTotal() == null ? BigDecimal.ZERO : i.getGrandTotal())
                .reduce(BigDecimal.ZERO, (left, right) -> left.add(right));
        return summary(filterCompany, invoices.stream().map(value -> value.getStatus()).toList(), total);
    }

    @Transactional(readOnly = true)
    public SaasReportSummary payments(UUID companyId, String status) {
        UUID filterCompany = resolveCompanyFilter(companyId);
        String normalized = blankToNull(status);
        Map<UUID, UUID> companyByInvoice = invoiceCompanyIndex();
        List<SaasPayment> payments = paymentRepository.findAll().stream()
                .filter(p -> filterCompany == null
                        || filterCompany.equals(companyByInvoice.get(p.getSaasInvoiceId())))
                .filter(p -> normalized == null || normalized.equals(p.getStatus()))
                .toList();
        BigDecimal total = payments.stream()
                .map(p -> p.getAmount() == null ? BigDecimal.ZERO : p.getAmount())
                .reduce(BigDecimal.ZERO, (left, right) -> left.add(right));
        return summary(filterCompany, payments.stream().map(value -> value.getStatus()).toList(), total);
    }

    @Transactional(readOnly = true)
    public SaasReportSummary outstanding(UUID companyId) {
        UUID filterCompany = resolveCompanyFilter(companyId);
        List<SaasInvoice> invoices = invoiceRepository.findAll().stream()
                .filter(i -> filterCompany == null || filterCompany.equals(i.getCompanyId()))
                .toList();
        BigDecimal total = invoices.stream()
                .map(i -> i.getOutstandingAmount() == null ? BigDecimal.ZERO : i.getOutstandingAmount())
                .reduce(BigDecimal.ZERO, (left, right) -> left.add(right));
        return summary(filterCompany, invoices.stream().map(value -> value.getStatus()).toList(), total);
    }

    @Transactional(readOnly = true)
    public SaasReportSummary refunds(UUID companyId, String status) {
        UUID filterCompany = resolveCompanyFilter(companyId);
        String normalized = blankToNull(status);
        Map<UUID, UUID> companyByPayment = paymentCompanyIndex();
        List<SaasRefund> refunds = refundRepository.findAll().stream()
                .filter(r -> filterCompany == null
                        || filterCompany.equals(companyByPayment.get(r.getSaasPaymentId())))
                .filter(r -> normalized == null || normalized.equals(r.getStatus()))
                .toList();
        BigDecimal total = refunds.stream()
                .map(r -> r.getAmount() == null ? BigDecimal.ZERO : r.getAmount())
                .reduce(BigDecimal.ZERO, (left, right) -> left.add(right));
        return summary(filterCompany, refunds.stream().map(value -> value.getStatus()).toList(), total);
    }

    @Transactional(readOnly = true)
    public SaasReportSummary coupons(UUID companyId, String status) {
        UUID filterCompany = resolveCompanyFilter(companyId);
        String normalized = blankToNull(status);
        List<SaasCoupon> coupons = couponRepository.findAll().stream()
                .filter(c -> filterCompany == null || filterCompany.equals(c.getCompanyId()))
                .filter(c -> normalized == null || normalized.equals(c.getStatus()))
                .toList();
        return summary(filterCompany, coupons.stream().map(value -> value.getStatus()).toList(), BigDecimal.ZERO);
    }

    private SaasReportSummary summary(UUID companyId, List<String> statuses, BigDecimal totalAmount) {
        Map<String, Long> byStatus = statuses.stream()
                .collect(Collectors.groupingBy(s -> s == null ? "UNKNOWN" : s.toUpperCase(Locale.ROOT),
                        LinkedHashMap::new, Collectors.counting()));
        return new SaasReportSummary(Instant.now(), companyId, statuses.size(), totalAmount, byStatus);
    }

    private Set<UUID> organizationIdsForCompany(UUID companyId) {
        return organizationRepository.findByCompanyIdOrderByNameAsc(companyId).stream()
                .map(value -> value.getId())
                .collect(Collectors.toSet());
    }

    private Map<UUID, UUID> invoiceCompanyIndex() {
        Map<UUID, UUID> index = new LinkedHashMap<>();
        for (SaasInvoice invoice : invoiceRepository.findAll()) {
            if (invoice.getId() != null && invoice.getCompanyId() != null) {
                index.put(invoice.getId(), invoice.getCompanyId());
            }
        }
        return index;
    }

    private Map<UUID, UUID> paymentCompanyIndex() {
        Map<UUID, UUID> companyByInvoice = invoiceCompanyIndex();
        Map<UUID, UUID> index = new LinkedHashMap<>();
        for (SaasPayment payment : paymentRepository.findAll()) {
            UUID companyId = payment.getSaasInvoiceId() == null
                    ? null : companyByInvoice.get(payment.getSaasInvoiceId());
            if (payment.getId() != null && companyId != null) {
                index.put(payment.getId(), companyId);
            }
        }
        return index;
    }

    private UUID resolveCompanyFilter(UUID requestedCompanyId) {
        authorizationService.requireAnyRole("SUPER_ADMIN", "COMPANY_ADMIN");
        var user = authorizationService.currentUser();
        if (user.hasRole("SUPER_ADMIN")) {
            return requestedCompanyId;
        }
        if (user.companyId() == null) {
            throw new AuthorizationException("COMPANY_CONTEXT_REQUIRED", "No company context is available");
        }
        return user.companyId();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
