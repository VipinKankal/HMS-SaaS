package com.hms.modules.laboratory.service;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.laboratory.entity.LabOrderItem;
import com.hms.modules.laboratory.entity.LabOrder;
import com.hms.modules.laboratory.repository.LabOrderItemRepository;
import com.hms.modules.laboratory.repository.LabOrderRepository;
import com.hms.modules.patientbilling.entity.PatientCharge;
import com.hms.modules.patientbilling.dto.request.PatientBillCreateRequest;
import com.hms.modules.patientbilling.dto.response.PatientBillResponse;
import com.hms.modules.patientbilling.repository.PatientChargeRepository;
import com.hms.modules.patientbilling.service.PatientBillService;
import com.hms.modules.pricing.service.LaboratoryPricing;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Service
public class LabOrderBillingService {
    private final LabOrderItemRepository items;
    private final LabOrderRepository orders;
    private final PatientChargeRepository charges;
    private final AuthorizationService auth;
    private final AuditService audit;
    private final JdbcTemplate jdbc;
    private final LaboratoryPricing pricing;
    private final PatientBillService patientBills;

    public LabOrderBillingService(LabOrderItemRepository items, LabOrderRepository orders,
            PatientChargeRepository charges, AuthorizationService auth, AuditService audit, JdbcTemplate jdbc,
            LaboratoryPricing pricing, PatientBillService patientBills) {
        this.items=items; this.orders=orders; this.charges=charges;
        this.auth=auth; this.audit=audit; this.jdbc=jdbc;
        this.pricing=pricing; this.patientBills=patientBills;
    }

    public record ChargePreview(UUID orderItemId, UUID testId, String testName, BigDecimal basePrice,
            BigDecimal sellingPrice, BigDecimal discountAmount, BigDecimal taxAmount, BigDecimal finalAmount,
            UUID pricingVersionId, String currency, String branchId) { }

    private record Source(LabOrderItem item, LabOrder order) { }

    private Source source(UUID id) {
        LabOrderItem item=items.findById(id).orElseThrow(() ->
                new ResourceNotFoundException("LAB_ORDER_ITEM_NOT_FOUND", "Laboratory order item not found"));
        LabOrder order=orders.findById(item.getLabOrderId()).orElseThrow(() ->
                new ResourceNotFoundException("LAB_ORDER_NOT_FOUND", "Laboratory order not found"));
        auth.requireOrganizationMatch(order.getOrganizationId());
        if (!auth.hasRole("HOSPITAL_OWNER") && !auth.requireBranchId().equals(order.getBranchId())) {
            throw new AuthorizationException("LAB_BRANCH_ACCESS_DENIED", "Order belongs to another branch");
        }
        return new Source(item,order);
    }

    @Transactional(readOnly=true)
    public ChargePreview previewCharge(UUID id) {
        auth.requireAnyRole("HOSPITAL_OWNER", "HOSPITAL_ADMIN", "RECEPTIONIST");
        Source source=source(id);
        PatientCharge existing=charges.findByLaboratoryOrderItemId(id);
        BigDecimal rate;
        UUID versionId;
        if (existing != null) {
            rate = existing.getUnitPrice();
            versionId = existing.getLaboratoryPricingVersionId();
        } else if (source.item().getPriceSnapshot() != null
                && source.item().getPricingVersionId() != null) {
            rate = snapshot(source);
            versionId = source.item().getPricingVersionId();
        } else {
            var effective = pricing.resolve(source.order().getOrganizationId(),
                    source.item().getLabTestMasterId(), source.order().getBranchId(), Instant.now());
            if (effective == null) {
                throw new BusinessValidationException(
                        "LAB_PRICING_PENDING", "No effective laboratory price is available for this order item");
            }
            rate = effective.rate();
            versionId = effective.versionId();
        }
        return new ChargePreview(id,source.item().getLabTestMasterId(),source.item().getTestNameSnapshot(),
                rate,rate,BigDecimal.ZERO,BigDecimal.ZERO,existing==null ? rate : existing.getGrossAmount(),
                versionId,
                "INR",source.order().getBranchId()==null ? null : source.order().getBranchId().toString());
    }

    @Transactional
    public PatientCharge createCharge(UUID id) {
        auth.requireAnyRole("HOSPITAL_ADMIN", "RECEPTIONIST");
        Source source = source(id);
        PatientCharge charge = createCharge(source, true);
        billOrder(source.order().getId(), false);
        return charge;
    }

    @Transactional
    public PatientBillResponse billOrderAfterCreation(UUID orderId) {
        auth.requireAnyPermission("LAB_ORDER_CREATE", "PATIENT_BILL_CREATE");
        return billOrder(orderId, false);
    }

    public void validateOrderAssociation(UUID patientId, UUID opdVisitId, UUID admissionId) {
        patientBills.validateClinicalOrderAssociation(patientId, opdVisitId, admissionId);
    }

    private PatientBillResponse billOrder(UUID orderId, boolean resolveMissingPricing) {
        LabOrder order = orders.findById(orderId).orElseThrow(() ->
                new ResourceNotFoundException("LAB_ORDER_NOT_FOUND", "Laboratory order not found"));
        auth.requireOrganizationMatch(order.getOrganizationId());
        if (!auth.hasRole("HOSPITAL_OWNER") && !auth.requireBranchId().equals(order.getBranchId())) {
            throw new AuthorizationException("LAB_BRANCH_ACCESS_DENIED", "Order belongs to another branch");
        }
        validateOrderAssociation(order.getPatientId(), order.getOpdVisitId(), order.getAdmissionId());
        var orderItems = items.findByLabOrderId(orderId);
        java.util.List<UUID> chargeIds = new java.util.ArrayList<>();
        for (LabOrderItem item : orderItems) {
            if (item.getPriceSnapshot() == null || item.getPricingVersionId() == null) {
                if (!resolveMissingPricing) continue;
                var effective = pricing.resolve(
                        order.getOrganizationId(), item.getLabTestMasterId(), order.getBranchId(), Instant.now());
                if (effective == null) {
                    throw new BusinessValidationException(
                            "LAB_PRICING_PENDING", "No effective laboratory price is available for this order item");
                }
                item.setPriceSnapshot(effective.rate());
                item.setPricingVersionId(effective.versionId());
                item.setUpdatedAt(Instant.now());
                items.save(item);
            }
            chargeIds.add(createCharge(new Source(item, order), resolveMissingPricing).getId());
        }
        if (chargeIds.isEmpty()) return null;
        return patientBills.createIssuedForLaboratoryOrder(new PatientBillCreateRequest(
                order.getPatientId(), chargeIds, order.getOpdVisitId(), order.getAdmissionId(),
                null, null, null, null, null));
    }

    private PatientCharge createCharge(Source source, boolean resolveMissingPricing) {
        UUID id = source.item().getId();
        lock("lab-charge:" + source.order().getOrganizationId() + ":" + id);
        PatientCharge existing = charges.findByLaboratoryOrderItemId(id);
        if (existing != null) return existing;
        if (source.item().getPriceSnapshot() == null || source.item().getPricingVersionId() == null) {
            if (!resolveMissingPricing) {
                throw new BusinessValidationException(
                        "LAB_PRICING_PENDING", "Order has no authorized price snapshot; billing requires pricing review");
            }
            var effective = pricing.resolve(source.order().getOrganizationId(),
                    source.item().getLabTestMasterId(), source.order().getBranchId(), Instant.now());
            if (effective == null) {
                throw new BusinessValidationException(
                        "LAB_PRICING_PENDING", "No effective laboratory price is available for this order item");
            }
            source.item().setPriceSnapshot(effective.rate());
            source.item().setPricingVersionId(effective.versionId());
            source.item().setUpdatedAt(Instant.now());
            items.save(source.item());
        }
        return createChargeWithSnapshot(source);
    }

    private PatientCharge createChargeWithSnapshot(Source source) {
        UUID id = source.item().getId();
        BigDecimal rate=snapshot(source);
        LabOrder order=source.order();
        PatientCharge charge=new PatientCharge();
        charge.setId(UUID.randomUUID());
        charge.setOrganizationId(order.getOrganizationId());
        charge.setBranchId(order.getBranchId());
        charge.setPatientId(order.getPatientId());
        charge.setServiceId(billingServiceId(source));
        charge.setOpdVisitId(order.getOpdVisitId());
        charge.setAdmissionId(order.getAdmissionId());
        charge.setQuantity(BigDecimal.ONE);
        charge.setUnitPrice(rate);
        charge.setGrossAmount(rate);
        charge.setChargeDate(Instant.now());
        charge.setStatus("ACTIVE");
        charge.setCreatedBy(auth.currentUserId());
        charge.setCreatedAt(Instant.now());
        charge.setUpdatedAt(Instant.now());
        charge.setLaboratoryOrderItemId(id);
        charge.setLaboratoryPricingVersionId(source.item().getPricingVersionId());
        PatientCharge saved=charges.save(charge);
        audit.record(AuditService.AuditEntry.of("LABORATORY_BILLING", "LAB_ORDER_ITEM_CHARGE_CREATE", "PatientCharge",saved.getId())
                .withOrganization(order.getOrganizationId()).withPatient(order.getPatientId()));
        return saved;
    }

    public String billingStatus(LabOrderItem item) {
        PatientCharge charge = charges.findByLaboratoryOrderItemId(item.getId());
        if (charge != null) return "BILLED".equals(charge.getStatus()) ? "BILLED" : "PENDING_BILLING";
        return item.getPriceSnapshot() == null || item.getPricingVersionId() == null
                ? "PENDING_PRICING" : "PENDING_BILLING";
    }

    @Transactional(readOnly=true)
    public boolean isBillable(UUID id) {
        auth.requireAnyRole("HOSPITAL_OWNER", "HOSPITAL_ADMIN", "RECEPTIONIST");
        source(id);
        // Preserve the established endpoint meaning: true means a charge already exists.
        return charges.existsByLaboratoryOrderItemId(id);
    }

    public UUID chargeIdForItem(UUID itemId) {
        PatientCharge charge = charges.findByLaboratoryOrderItemId(itemId);
        return charge == null ? null : charge.getId();
    }

    public UUID billIdForOrder(UUID orderId) {
        return jdbc.query("""
                select distinct i.patient_bill_id
                from patient_bill_items i
                join patient_charges c on c.id=i.patient_charge_id
                join lab_order_items oi on oi.id=c.laboratory_order_item_id
                where oi.lab_order_id=?
                order by i.patient_bill_id
                limit 1
                """, (rs, row) -> rs.getObject(1, UUID.class), orderId)
                .stream().findFirst().orElse(null);
    }

    public boolean hasCollectedSample(UUID orderId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                select exists(select 1 from lab_samples
                              where lab_order_id=? and status in ('COLLECTED','RECEIVED'))
                """, Boolean.class, orderId));
    }

    private BigDecimal snapshot(Source source) {
        if ("CANCELLED".equals(source.order().getStatus()) || "CANCELLED".equals(source.item().getStatus()))
            throw new BusinessValidationException("LAB_ORDER_CANCELLED", "Cancelled laboratory work cannot be charged");
        LabOrderItem item=source.item();
        if (item.getPricingVersionId()==null || item.getPriceSnapshot()==null || item.getPriceSnapshot().signum()<0)
            throw new BusinessValidationException("LAB_PRICING_PENDING", "Order has no authorized price snapshot; billing requires pricing review");
        // Preserve the authorized order amount even after later prices become effective.
        return item.getPriceSnapshot();
    }

    private void lock(String key) {
        jdbc.queryForObject("select pg_advisory_xact_lock(hashtextextended(?,0))",Object.class,key);
    }

    private UUID billingServiceId(Source source) {
        LabOrder order=source.order();
        LabOrderItem item=source.item();
        lock("lab-service:" + order.getOrganizationId() + ":" + item.getLabTestMasterId() + ":" + order.getBranchId());
        var links=jdbc.query("""
                select l.service_id from lab_billing_service_links l join service_masters s on s.id=l.service_id
                where l.test_id=? and l.branch_id=? and s.organization_id=? and s.branch_id=?
                """,(rs,n)->rs.getObject(1,UUID.class),item.getLabTestMasterId(),order.getBranchId(),
                order.getOrganizationId(),order.getBranchId());
        if (!links.isEmpty()) return links.getFirst();
        UUID serviceId=UUID.randomUUID();
        // This is a technical billing identity; it has no independently editable/default price.
        jdbc.update("""
                insert into service_masters(id,organization_id,branch_id,code,name,service_type,status,created_at,updated_at)
                values(?,?,?,?,?,'LAB_TEST','ACTIVE',now(),now())
                """,serviceId,order.getOrganizationId(),order.getBranchId(),"LAB-"+serviceId,item.getTestNameSnapshot());
        jdbc.update("insert into lab_billing_service_links(test_id,branch_id,service_id) values(?,?,?)",
                item.getLabTestMasterId(),order.getBranchId(),serviceId);
        return serviceId;
    }
}
