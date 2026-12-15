package com.hms.modules.report.provider;












import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.report.dto.response.ReportColumn;
import com.hms.modules.report.entity.ReportDefinition;
import com.hms.modules.report.security.ReportPermissions;
/**
 * Catalogue of the authorized reports the platform exposes (§42). A report can only be queried or
 * exported if it is registered here, so clients can never request arbitrary data sources.
 */
@Component
public class ReportRegistry {

    public static final String PATIENT_REGISTER = "PATIENT_REGISTER";
    public static final String LAB_ORDER_REGISTER = "LAB_ORDER_REGISTER";
    public static final String OPD_VISIT_REGISTER = "OPD_VISIT_REGISTER";
    public static final String APPOINTMENT_REGISTER = "APPOINTMENT_REGISTER";
    public static final String ADMISSION_REGISTER = "ADMISSION_REGISTER";
    public static final String OCCUPANCY_REGISTER = "OCCUPANCY_REGISTER";
    public static final String RADIOLOGY_REGISTER = "RADIOLOGY_REGISTER";
    public static final String PATIENT_BILLING_REGISTER = "PATIENT_BILLING_REGISTER";
    public static final String PAYMENT_REGISTER = "PAYMENT_REGISTER";
    public static final String OUTSTANDING_REGISTER = "OUTSTANDING_REGISTER";
    public static final String REFUND_REGISTER = "REFUND_REGISTER";

    private final Map<String, ReportDefinition> definitions;

    public ReportRegistry(PatientRegisterProvider patientRegisterProvider,
                          LabOrderRegisterProvider labOrderRegisterProvider,
                          OpdVisitReportProvider opdVisitReportProvider,
                          AppointmentReportProvider appointmentReportProvider,
                          AdmissionReportProvider admissionReportProvider,
                          OccupancyReportProvider occupancyReportProvider,
                          RadiologyReportProvider radiologyReportProvider,
                          PatientBillingReportProvider patientBillingReportProvider,
                          PaymentReportProvider paymentReportProvider,
                          OutstandingReportProvider outstandingReportProvider,
                          RefundReportProvider refundReportProvider) {
        Map<String, ReportDefinition> registered = new LinkedHashMap<>();
        register(registered, new ReportDefinition(
                PATIENT_REGISTER, "Patient Register", "PATIENT", ReportPermissions.VIEW,
                List.of(
                        new ReportColumn("uhid", "UHID"),
                        new ReportColumn("firstName", "First Name"),
                        new ReportColumn("lastName", "Last Name"),
                        new ReportColumn("dateOfBirth", "Date Of Birth"),
                        new ReportColumn("genderId", "Gender"),
                        new ReportColumn("status", "Status"),
                        new ReportColumn("createdAt", "Created At")),
                patientRegisterProvider));
        register(registered, new ReportDefinition(
                LAB_ORDER_REGISTER, "Laboratory Order Register", "LABORATORY", ReportPermissions.VIEW,
                List.of(
                        new ReportColumn("orderNumber", "Order Number"),
                        new ReportColumn("patientId", "Patient"),
                        new ReportColumn("status", "Status"),
                        new ReportColumn("priority", "Priority"),
                        new ReportColumn("orderedAt", "Ordered At"),
                        new ReportColumn("createdAt", "Created At")),
                labOrderRegisterProvider));
        register(registered, new ReportDefinition(
                OPD_VISIT_REGISTER, "OPD Visit Register", "OPD", ReportPermissions.VIEW,
                List.of(
                        new ReportColumn("visitNumber", "Visit Number"),
                        new ReportColumn("patientId", "Patient"),
                        new ReportColumn("doctorId", "Doctor"),
                        new ReportColumn("departmentId", "Department"),
                        new ReportColumn("status", "Status"),
                        new ReportColumn("checkInAt", "Check In At"),
                        new ReportColumn("consultationStartedAt", "Consultation Started At"),
                        new ReportColumn("completedAt", "Completed At"),
                        new ReportColumn("createdAt", "Created At")),
                opdVisitReportProvider));
        register(registered, new ReportDefinition(
                APPOINTMENT_REGISTER, "Appointment Register", "APPOINTMENT", ReportPermissions.VIEW,
                List.of(
                        new ReportColumn("appointmentNumber", "Appointment Number"),
                        new ReportColumn("patientId", "Patient"),
                        new ReportColumn("doctorId", "Doctor"),
                        new ReportColumn("departmentId", "Department"),
                        new ReportColumn("status", "Status"),
                        new ReportColumn("scheduledStartAt", "Scheduled Start"),
                        new ReportColumn("scheduledEndAt", "Scheduled End"),
                        new ReportColumn("reason", "Reason"),
                        new ReportColumn("createdAt", "Created At")),
                appointmentReportProvider));
        register(registered, new ReportDefinition(
                ADMISSION_REGISTER, "IPD Admission Register", "IPD", ReportPermissions.VIEW,
                List.of(
                        new ReportColumn("admissionNumber", "Admission Number"),
                        new ReportColumn("patientId", "Patient"),
                        new ReportColumn("admissionTypeId", "Admission Type"),
                        new ReportColumn("admissionTypeCode", "Admission Type Code"),
                        new ReportColumn("admittingDoctorId", "Admitting Doctor"),
                        new ReportColumn("admittedAt", "Admitted At"),
                        new ReportColumn("dischargeAt", "Discharge At"),
                        new ReportColumn("status", "Status"),
                        new ReportColumn("reason", "Reason"),
                        new ReportColumn("createdAt", "Created At")),
                admissionReportProvider));
        register(registered, new ReportDefinition(
                OCCUPANCY_REGISTER, "Bed Occupancy Register", "IPD", ReportPermissions.VIEW,
                List.of(
                        new ReportColumn("bedId", "Bed ID"),
                        new ReportColumn("bedNumber", "Bed Number"),
                        new ReportColumn("bedType", "Bed Type"),
                        new ReportColumn("status", "Status"),
                        new ReportColumn("wardId", "Ward"),
                        new ReportColumn("roomId", "Room"),
                        new ReportColumn("organizationId", "Organization"),
                        new ReportColumn("branchId", "Branch")),
                occupancyReportProvider));
        register(registered, new ReportDefinition(
                RADIOLOGY_REGISTER, "Radiology Study Register", "RADIOLOGY", ReportPermissions.VIEW,
                List.of(
                        new ReportColumn("studyId", "Study ID"),
                        new ReportColumn("radiologyOrderId", "Order ID"),
                        new ReportColumn("modalityId", "Modality"),
                        new ReportColumn("status", "Status"),
                        new ReportColumn("performedAt", "Performed At"),
                        new ReportColumn("completedAt", "Completed At"),
                        new ReportColumn("technicianUserId", "Technician"),
                        new ReportColumn("createdAt", "Created At")),
                radiologyReportProvider));
        register(registered, new ReportDefinition(
                PATIENT_BILLING_REGISTER, "Patient Billing Register", "BILLING", ReportPermissions.VIEW,
                List.of(
                        new ReportColumn("billNumber", "Bill Number"),
                        new ReportColumn("patientId", "Patient"),
                        new ReportColumn("status", "Status"),
                        new ReportColumn("grossAmount", "Gross Amount"),
                        new ReportColumn("discountAmount", "Discount Amount"),
                        new ReportColumn("taxAmount", "Tax Amount"),
                        new ReportColumn("grandTotal", "Grand Total"),
                        new ReportColumn("paidAmount", "Paid Amount"),
                        new ReportColumn("outstandingAmount", "Outstanding Amount"),
                        new ReportColumn("issuedAt", "Issued At"),
                        new ReportColumn("createdAt", "Created At")),
                patientBillingReportProvider));
        register(registered, new ReportDefinition(
                PAYMENT_REGISTER, "Patient Payment Register", "BILLING", ReportPermissions.VIEW,
                List.of(
                        new ReportColumn("paymentId", "Payment ID"),
                        new ReportColumn("patientBillId", "Bill ID"),
                        new ReportColumn("patientId", "Patient"),
                        new ReportColumn("paymentMethodId", "Payment Method"),
                        new ReportColumn("amount", "Amount"),
                        new ReportColumn("currencyCode", "Currency"),
                        new ReportColumn("status", "Status"),
                        new ReportColumn("paidAt", "Paid At"),
                        new ReportColumn("referenceNumber", "Reference Number"),
                        new ReportColumn("createdAt", "Created At")),
                paymentReportProvider));
        register(registered, new ReportDefinition(
                OUTSTANDING_REGISTER, "Outstanding Bills Register", "BILLING", ReportPermissions.VIEW,
                List.of(
                        new ReportColumn("billNumber", "Bill Number"),
                        new ReportColumn("patientId", "Patient"),
                        new ReportColumn("status", "Status"),
                        new ReportColumn("grandTotal", "Grand Total"),
                        new ReportColumn("paidAmount", "Paid Amount"),
                        new ReportColumn("outstandingAmount", "Outstanding Amount"),
                        new ReportColumn("issuedAt", "Issued At"),
                        new ReportColumn("createdAt", "Created At")),
                outstandingReportProvider));
        register(registered, new ReportDefinition(
                REFUND_REGISTER, "Patient Refund Register", "BILLING", ReportPermissions.VIEW,
                List.of(
                        new ReportColumn("refundId", "Refund ID"),
                        new ReportColumn("patientPaymentId", "Payment ID"),
                        new ReportColumn("refundMethodId", "Refund Method"),
                        new ReportColumn("amount", "Amount"),
                        new ReportColumn("reason", "Reason"),
                        new ReportColumn("status", "Status"),
                        new ReportColumn("requestedBy", "Requested By"),
                        new ReportColumn("approvedBy", "Approved By"),
                        new ReportColumn("processedAt", "Processed At"),
                        new ReportColumn("createdAt", "Created At")),
                refundReportProvider));
        this.definitions = Map.copyOf(registered);
    }

    private static void register(Map<String, ReportDefinition> target, ReportDefinition definition) {
        target.put(definition.code(), definition);
    }

    public Collection<ReportDefinition> definitions() {
        return definitions.values();
    }

    public Optional<ReportDefinition> find(String code) {
        if (code == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(definitions.get(code.toUpperCase(java.util.Locale.ROOT)));
    }

    public ReportDefinition require(String code) {
        return find(code).orElseThrow(() ->
                new ResourceNotFoundException("REPORT_NOT_FOUND", "Report is not available: " + code));
    }
}
