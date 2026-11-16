package com.hms.modules.saasbilling.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import com.hms.security.AuthorizationService;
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
 * and must never be merged with patient revenue (spec 67). Access is restricted to SUPER_ADMIN.
 */
@Service
public class SaasReportService {

    private final SubscriptionRepository subscriptionRepository;
    private final SaasInvoiceRepository invoiceRepository;
    private final SaasPaymentRepository paymentRepository;
    private final SaasRefundRepository refundRepository;
    private final SaasCouponRepository couponRepository;
    private final AuthorizationService authorizationService;

    public SaasReportService(SubscriptionRepository subscriptionRepository,
                             SaasInvoiceRepository invoiceRepository,
                             SaasPaymentRepository paymentRepository,
                             SaasRefundRepository refundRepository,
                             SaasCouponRepository couponRepository,
                             AuthorizationService authorizationService) {
        this.subscriptionRepository = subscriptionRepository;
        this.invoiceRepository = invoiceRepository;
        this.paymentRepository = paymentRepository;
        this.refundRepository = refundRepository;
        this.couponRepository = couponRepository;
        this.authorizationService = authorizationService;
    }

    @Transactional(readOnly = true)
    public SaasReportSummary subscriptions() {
        authorizationService.requireAnyRole("SUPER_ADMIN");
        List<Subscription> subscriptions = subscriptionRepository.findAll();
        BigDecimal total = subscriptions.stream()
                .map(s -> s.getPriceSnapshot() == null ? BigDecimal.ZERO : s.getPriceSnapshot())
                .reduce(BigDecimal.ZERO, (left, right) -> left.add(right));
        return summary(subscriptions.stream().map(value -> value.getStatus()).toList(), total);
    }

    @Transactional(readOnly = true)
    public SaasReportSummary invoices(String status) {
        authorizationService.requireAnyRole("SUPER_ADMIN");
        String normalized = blankToNull(status);
        List<SaasInvoice> invoices = invoiceRepository.findAll().stream()
                .filter(i -> normalized == null || normalized.equals(i.getStatus()))
                .toList();
        BigDecimal total = invoices.stream()
                .map(i -> i.getGrandTotal() == null ? BigDecimal.ZERO : i.getGrandTotal())
                .reduce(BigDecimal.ZERO, (left, right) -> left.add(right));
        return summary(invoices.stream().map(value -> value.getStatus()).toList(), total);
    }

    @Transactional(readOnly = true)
    public SaasReportSummary payments(String status) {
        authorizationService.requireAnyRole("SUPER_ADMIN");
        String normalized = blankToNull(status);
        List<SaasPayment> payments = paymentRepository.findAll().stream()
                .filter(p -> normalized == null || normalized.equals(p.getStatus()))
                .toList();
        BigDecimal total = payments.stream()
                .map(p -> p.getAmount() == null ? BigDecimal.ZERO : p.getAmount())
                .reduce(BigDecimal.ZERO, (left, right) -> left.add(right));
        return summary(payments.stream().map(value -> value.getStatus()).toList(), total);
    }

    @Transactional(readOnly = true)
    public SaasReportSummary outstanding() {
        authorizationService.requireAnyRole("SUPER_ADMIN");
        List<SaasInvoice> invoices = invoiceRepository.findAll();
        BigDecimal total = invoices.stream()
                .map(i -> i.getOutstandingAmount() == null ? BigDecimal.ZERO : i.getOutstandingAmount())
                .reduce(BigDecimal.ZERO, (left, right) -> left.add(right));
        return summary(invoices.stream().map(value -> value.getStatus()).toList(), total);
    }

    @Transactional(readOnly = true)
    public SaasReportSummary refunds(String status) {
        authorizationService.requireAnyRole("SUPER_ADMIN");
        String normalized = blankToNull(status);
        List<SaasRefund> refunds = refundRepository.findAll().stream()
                .filter(r -> normalized == null || normalized.equals(r.getStatus()))
                .toList();
        BigDecimal total = refunds.stream()
                .map(r -> r.getAmount() == null ? BigDecimal.ZERO : r.getAmount())
                .reduce(BigDecimal.ZERO, (left, right) -> left.add(right));
        return summary(refunds.stream().map(value -> value.getStatus()).toList(), total);
    }

    @Transactional(readOnly = true)
    public SaasReportSummary coupons(String status) {
        authorizationService.requireAnyRole("SUPER_ADMIN");
        String normalized = blankToNull(status);
        List<SaasCoupon> coupons = couponRepository.findAll().stream()
                .filter(c -> normalized == null || normalized.equals(c.getStatus()))
                .toList();
        return summary(coupons.stream().map(value -> value.getStatus()).toList(), BigDecimal.ZERO);
    }

    private SaasReportSummary summary(List<String> statuses, BigDecimal totalAmount) {
        Map<String, Long> byStatus = statuses.stream()
                .collect(Collectors.groupingBy(s -> s == null ? "UNKNOWN" : s.toUpperCase(Locale.ROOT),
                        LinkedHashMap::new, Collectors.counting()));
        return new SaasReportSummary(Instant.now(), statuses.size(), totalAmount, byStatus);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
