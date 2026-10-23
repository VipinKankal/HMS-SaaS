package com.hms.modules.pricing.service;

import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.doctor.entity.DoctorProfile;
import com.hms.modules.doctor.repository.DoctorProfileRepository;
import com.hms.modules.laboratory.repository.LabOrderItemRepository;
import com.hms.modules.laboratory.repository.LabTestMasterRepository;
import com.hms.modules.master.repository.ServiceMasterRepository;
import com.hms.modules.pricing.dto.response.PricingImpactResponse;
import com.hms.modules.patientbilling.repository.PatientBillItemRepository;
import com.hms.modules.patientbilling.repository.PatientRefundRepository;
import com.hms.modules.pricing.entity.ServicePriceVersion;
import com.hms.modules.pricing.repository.ServicePriceVersionRepository;
import com.hms.modules.radiology.repository.RadiologyOrderRepository;
import com.hms.modules.radiology.repository.RadiologyProcedureRepository;
import com.hms.modules.user.repository.UserRepository;
import com.hms.modules.appointment.repository.AppointmentRepository;
import com.hms.modules.opd.repository.OpdVisitRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Pricing impact analytics for one price version. Money is strictly separated
 * into billed / collected / refunded:
 *
 * <ul>
 *   <li><b>billed</b> - sum of patient_bill_items.total_amount for charges linked
 *       (via service_masters code match in the same organization) to the catalog
 *       item, issued inside the period.</li>
 *   <li><b>collected</b> - bill.paid_amount attributed to those items pro-rata by
 *       item total / bill grand total.</li>
 *   <li><b>refunded</b> - committed refunds (APPROVED/PROCESSED) on those bills,
 *       attributed with the same pro-rata share.</li>
 * </ul>
 *
 * <p>When the catalog item has no billable service-masters entry yet
 * (linkedBillableServices = 0) the money columns are honestly zero while usage
 * metrics still reflect real orders/visits.</p>
 */
@Service
public class OwnerPricingImpactService {

    private static final List<String> COMMITTED_REFUND_STATUSES = List.of("APPROVED", "PROCESSED");
    private static final MathContext SHARE_CONTEXT = new MathContext(16, RoundingMode.HALF_UP);

    private final ServicePriceVersionRepository versionRepository;
    private final LabTestMasterRepository labTestMasterRepository;
    private final RadiologyProcedureRepository radiologyProcedureRepository;
    private final DoctorProfileRepository doctorProfileRepository;
    private final UserRepository userRepository;
    private final ServiceMasterRepository serviceMasterRepository;
    private final PatientBillItemRepository patientBillItemRepository;
    private final PatientRefundRepository patientRefundRepository;
    private final LabOrderItemRepository labOrderItemRepository;
    private final RadiologyOrderRepository radiologyOrderRepository;
    private final AppointmentRepository appointmentRepository;
    private final OpdVisitRepository opdVisitRepository;

    public OwnerPricingImpactService(ServicePriceVersionRepository versionRepository,
                                     LabTestMasterRepository labTestMasterRepository,
                                     RadiologyProcedureRepository radiologyProcedureRepository,
                                     DoctorProfileRepository doctorProfileRepository,
                                     UserRepository userRepository,
                                     ServiceMasterRepository serviceMasterRepository,
                                     PatientBillItemRepository patientBillItemRepository,
                                     PatientRefundRepository patientRefundRepository,
                                     LabOrderItemRepository labOrderItemRepository,
                                     RadiologyOrderRepository radiologyOrderRepository,
                                     AppointmentRepository appointmentRepository,
                                     OpdVisitRepository opdVisitRepository) {
        this.versionRepository = versionRepository;
        this.labTestMasterRepository = labTestMasterRepository;
        this.radiologyProcedureRepository = radiologyProcedureRepository;
        this.doctorProfileRepository = doctorProfileRepository;
        this.userRepository = userRepository;
        this.serviceMasterRepository = serviceMasterRepository;
        this.patientBillItemRepository = patientBillItemRepository;
        this.patientRefundRepository = patientRefundRepository;
        this.labOrderItemRepository = labOrderItemRepository;
        this.radiologyOrderRepository = radiologyOrderRepository;
        this.appointmentRepository = appointmentRepository;
        this.opdVisitRepository = opdVisitRepository;
    }

    @Transactional(readOnly = true)
    public PricingImpactResponse computeImpact(UUID organizationId, UUID versionId,
                                               Instant from, Instant to) {
        ServicePriceVersion version = versionRepository.findByIdAndOrganizationId(versionId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("PRICE_VERSION_NOT_FOUND",
                        "Price version not found"));

        Instant periodStart = from != null ? from : version.getEffectiveFrom();
        Instant periodEnd = to != null ? to : Instant.now();
        if (periodStart.isAfter(periodEnd)) {
            throw new BusinessValidationException("PRICING_IMPACT_INVALID_PERIOD",
                    "periodStart must not be after periodEnd");
        }

        String kind = version.getServiceKind();
        UUID serviceId = version.getServiceId();
        String[] name = resolveServiceNameAndCode(kind, serviceId);

        long usageCount = 0;
        String usageLabel;
        BigDecimal orderedValue = null;
        BigDecimal estimatedValue = null;

        if (ServicePriceVersion.KIND_LAB_TEST.equals(kind)) {
            usageLabel = "lab test items ordered";
            List<Object[]> rows = labOrderItemRepository.aggregateForOwner(
                    serviceId, organizationId, version.getBranchId(), periodStart, periodEnd);
            if (!rows.isEmpty() && rows.get(0) != null && rows.get(0)[0] != null) {
                usageCount = ((Number) rows.get(0)[0]).longValue();
                orderedValue = toMoney(rows.get(0)[1]);
            }
        } else if (ServicePriceVersion.KIND_RADIOLOGY_PROCEDURE.equals(kind)) {
            usageLabel = "imaging orders placed";
            usageCount = radiologyOrderRepository.countForOwner(
                    serviceId, organizationId, version.getBranchId(), periodStart, periodEnd);
            estimatedValue = version.getPrice()
                    .multiply(BigDecimal.valueOf(usageCount), SHARE_CONTEXT)
                    .setScale(4, RoundingMode.HALF_UP);
        } else {
            usageLabel = "completed OPD visits by the doctor";
            UUID doctorUserId = doctorProfileRepository.findById(serviceId)
.map(doctorProfile -> doctorProfile.getUserId())
                    .orElse(null);
            if (doctorUserId != null) {
                usageCount = opdVisitRepository.countForOwner(
                        organizationId, version.getBranchId(), doctorUserId, "COMPLETED",
                        periodStart, periodEnd);
            }
            long completedAppointments = appointmentRepository.countForOwner(
                    organizationId, version.getBranchId(), serviceId, "COMPLETED",
                    periodStart, periodEnd);
            estimatedValue = version.getPrice()
                    .multiply(BigDecimal.valueOf(usageCount), SHARE_CONTEXT)
                    .setScale(4, RoundingMode.HALF_UP);
            if (completedAppointments > usageCount) {
                usageLabel = "completed OPD visits by the doctor (completed appointments: "
                        + completedAppointments + ")";
            }
        }

        BigDecimal billed = BigDecimal.ZERO;
        BigDecimal collected = BigDecimal.ZERO;
        BigDecimal refunded = BigDecimal.ZERO;
        long billCount = 0;
        long linkedBillableServices = 0;
        String serviceCode = name[1];
        if (serviceCode != null && !serviceCode.isBlank()) {
            List<UUID> billableIds = serviceMasterRepository.findBillableIdsByCode(
                    organizationId, serviceCode);
            linkedBillableServices = billableIds.size();
            if (!billableIds.isEmpty()) {
                List<Object[]> items = patientBillItemRepository.findImpactItems(
                        organizationId, version.getBranchId(), billableIds, periodStart, periodEnd);
                Map<UUID, BigDecimal> serviceTotalByBill = new HashMap<>();
                Map<UUID, BigDecimal> grandTotalByBill = new HashMap<>();
                Map<UUID, BigDecimal> paidByBill = new HashMap<>();
                Set<UUID> billIds = new LinkedHashSet<>();
                for (Object[] row : items) {
                    UUID billId = (UUID) row[0];
                    BigDecimal itemTotal = toMoney(row[1]);
                    billIds.add(billId);
                    billed = billed.add(itemTotal);
                    serviceTotalByBill.merge(billId, itemTotal, (left, right) -> left.add(right));
                    grandTotalByBill.put(billId, toMoney(row[2]));
                    paidByBill.put(billId, toMoney(row[3]));
                }
                for (UUID billId : billIds) {
                    BigDecimal share = share(serviceTotalByBill.get(billId),
                            grandTotalByBill.get(billId));
                    BigDecimal billPaid = paidByBill.getOrDefault(billId, BigDecimal.ZERO);
                    collected = collected.add(billPaid.multiply(share, SHARE_CONTEXT));
                    BigDecimal billRefunded = patientRefundRepository.sumCommittedByBillId(
                            billId, COMMITTED_REFUND_STATUSES);
                    refunded = refunded.add((billRefunded == null ? BigDecimal.ZERO : billRefunded)
                            .multiply(share, SHARE_CONTEXT));
                }
                billCount = billIds.size();
            }
        }

        return new PricingImpactResponse(
                version.getId(),
                kind,
                serviceId,
                name[0],
                serviceCode,
                version.getBranchId(),
                version.getPreviousPrice(),
                version.getPrice(),
                version.getCurrencyCode(),
                version.getEffectiveFrom(),
                periodStart,
                periodEnd,
                usageCount,
                usageLabel,
                orderedValue == null ? null : orderedValue.setScale(4, RoundingMode.HALF_UP),
                estimatedValue,
                billed.setScale(4, RoundingMode.HALF_UP),
                collected.setScale(4, RoundingMode.HALF_UP),
                refunded.setScale(4, RoundingMode.HALF_UP),
                collected.subtract(refunded).setScale(4, RoundingMode.HALF_UP),
                billCount,
                linkedBillableServices,
                Instant.now());
    }

    private static BigDecimal share(BigDecimal serviceTotal, BigDecimal grandTotal) {
        if (serviceTotal == null || grandTotal == null || grandTotal.signum() <= 0) {
            return BigDecimal.ZERO;
        }
        return serviceTotal.divide(grandTotal, 8, RoundingMode.HALF_UP);
    }

    private static BigDecimal toMoney(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        if (value instanceof Number number) {
            return BigDecimal.valueOf(number.doubleValue());
        }
        return BigDecimal.ZERO;
    }

    private String[] resolveServiceNameAndCode(String kind, UUID serviceId) {
        if (ServicePriceVersion.KIND_LAB_TEST.equals(kind)) {
            return labTestMasterRepository.findById(serviceId)
                    .map(t -> new String[]{t.getName(), t.getCode()})
                    .orElse(new String[]{null, null});
        }
        if (ServicePriceVersion.KIND_RADIOLOGY_PROCEDURE.equals(kind)) {
            return radiologyProcedureRepository.findById(serviceId)
                    .map(p -> new String[]{p.getName(), p.getCode()})
                    .orElse(new String[]{null, null});
        }
        DoctorProfile doctor = doctorProfileRepository.findById(serviceId).orElse(null);
        if (doctor == null) {
            return new String[]{null, null};
        }
        String fullName = doctor.getUserId() == null ? null
                : userRepository.findById(doctor.getUserId())
                        .map(u -> ((u.getFirstName() == null ? "" : u.getFirstName()) + " "
                                + (u.getLastName() == null ? "" : u.getLastName())).trim())
                        .orElse(null);
        return new String[]{fullName, doctor.getMedicalRegistrationNumber()};
    }
}
