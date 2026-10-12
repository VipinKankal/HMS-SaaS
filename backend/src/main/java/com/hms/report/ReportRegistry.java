package com.hms.report;

import com.hms.common.exception.ResourceNotFoundException;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Catalogue of the authorized reports the platform exposes (§42). A report can only be queried or
 * exported if it is registered here, so clients can never request arbitrary data sources.
 */
@Component
public class ReportRegistry {

    public static final String PATIENT_REGISTER = "PATIENT_REGISTER";
    public static final String LAB_ORDER_REGISTER = "LAB_ORDER_REGISTER";

    private final Map<String, ReportDefinition> definitions;

    public ReportRegistry(PatientRegisterProvider patientRegisterProvider,
                          LabOrderRegisterProvider labOrderRegisterProvider) {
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
