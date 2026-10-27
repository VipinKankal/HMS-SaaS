package com.hms.config;

import com.hms.common.response.ApiError;
import com.hms.common.response.ApiErrorResponse;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import io.swagger.v3.oas.models.tags.Tag;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** Documentation only: runtime authorization remains in the security chain and services. */
@Configuration
public class OpenApiConfiguration {
    private static final Set<String> PUBLIC = Set.of(
            "/api/v1/auth/login", "/api/v1/auth/refresh", "/api/v1/auth/forgot-password",
            "/api/v1/auth/reset-password", "/api/v1/portal/auth/login");

    @Bean
    OpenAPI hmsOpenApi(@Value("${hms.openapi.server-url:/}") String serverUrl,
                      @Value("${hms.openapi.version:0.1.0}") String version) {
        var components = new Components()
                .addSecuritySchemes("staffJwt", new SecurityScheme().type(SecurityScheme.Type.HTTP)
                        .scheme("bearer").bearerFormat("JWT").description("Staff accessToken from POST /api/v1/auth/login."))
                .addSecuritySchemes("portalSession", new SecurityScheme().type(SecurityScheme.Type.HTTP)
                        .scheme("bearer").description("Opaque patient portal token from POST /api/v1/portal/auth/login; not a staff JWT."))
                .addSecuritySchemes("webhookSignature", new SecurityScheme().type(SecurityScheme.Type.APIKEY)
                        .in(SecurityScheme.In.HEADER).name("X-Webhook-Signature")
                        .description("Hex HMAC-SHA256 of timestamp + '.' + exact request bytes. Also supply X-Webhook-Timestamp (epoch seconds, within 300 seconds)."));
        ModelConverters.getInstance().read(ApiErrorResponse.class).forEach(components::addSchemas);
        ModelConverters.getInstance().read(ApiError.class).forEach(components::addSchemas);
        return new OpenAPI().components(components)
                .info(new Info().title("HMS SaaS API").version(version)
                        .description("Hospital management modular monolith. Staff APIs require tenant-scoped JWTs and service permissions; patient portal sessions and signed webhooks use separate authentication. Examples are synthetic."))
                .servers(List.of(new Server().url(serverUrl).description("API origin (paths already include /api/v1)")))
                .tags(roleWorkflowTags());
    }

    private List<Tag> roleWorkflowTags() {
        return List.of(
                // ==================== DOCTOR WORKFLOW ====================
                new Tag().name("01 Doctor - Authentication").description("Doctor login, MFA, token refresh, logout"),
                new Tag().name("02 Doctor - Profile & Settings").description("Doctor profile management, schedule, fees, leaves, blocked slots"),
                new Tag().name("03 Doctor - Dashboard").description("Doctor dashboard, today's appointments, queue, stats"),
                new Tag().name("04 Doctor - Appointments").description("View, confirm, check-in, complete, cancel appointments"),
                new Tag().name("05 Doctor - Patient Management").description("Patient search, details, vitals, consents, identifiers, contacts"),
                new Tag().name("06 Doctor - Consultation").description("Start, update, complete, amend consultations; clinical notes"),
                new Tag().name("07 Doctor - Prescriptions").description("Create, update, activate, complete, cancel prescriptions"),
                new Tag().name("08 Doctor - Lab & Radiology Orders").description("Create and manage lab/radiology orders for patients"),
                new Tag().name("09 Doctor - Medical Records & Reports").description("View patient medical history, documents, reports, discharge summaries"),
                new Tag().name("10 Doctor - Follow-ups & Notifications").description("Follow-up appointments, notifications, referrals"),
                new Tag().name("11 Doctor - Logout").description("Doctor logout, session management"),

                // ==================== PATIENT PORTAL WORKFLOW ====================
                new Tag().name("01 Patient Portal - Authentication").description("Patient login, logout, session management"),
                new Tag().name("02 Patient Portal - Profile").description("Patient profile, demographic info, insurance"),
                new Tag().name("03 Patient Portal - Appointments").description("View, book, cancel, reschedule appointments"),
                new Tag().name("04 Patient Portal - Medical Records").description("View consultations, prescriptions, lab results, radiology reports"),
                new Tag().name("05 Patient Portal - Bills & Payments").description("View bills, make payments, view receipts, refunds"),
                new Tag().name("06 Patient Portal - Documents").description("View and download medical documents"),
                new Tag().name("07 Patient Portal - Notifications").description("View and manage notifications"),

                // ==================== RECEPTIONIST WORKFLOW ====================
                new Tag().name("01 Receptionist - Authentication").description("Receptionist login, logout, session management"),
                new Tag().name("02 Receptionist - Patient Registration").description("Create, update, search patients; manage contacts, identifiers, consents"),
                new Tag().name("03 Receptionist - Appointment Management").description("Book, confirm, check-in, cancel, reschedule, no-show appointments"),
                new Tag().name("04 Receptionist - OPD Visit Management").description("Manage OPD visits, queue, visit types, status updates"),
                new Tag().name("05 Receptionist - Billing & Payments").description("Create bills, charges, payments, receipts, refunds"),
                new Tag().name("06 Receptionist - Admissions (IPD)").description("Create and manage inpatient admissions, bed assignments"),
                new Tag().name("07 Receptionist - Reports").description("Daily reports, appointment reports, billing reports"),

                // ==================== ADMIN WORKFLOW ====================
                new Tag().name("01 Admin - Authentication").description("Admin login, logout, session management"),
                new Tag().name("02 Admin - User Management").description("Create, update, disable, unlock users; assign branches/departments"),
                new Tag().name("03 Admin - Role & Permission Management").description("Manage roles, permissions, user-role assignments"),
                new Tag().name("04 Admin - Organization & Branch Management").description("Manage organizations, branches, settings, holidays"),
                new Tag().name("05 Admin - Company & Subscription Management").description("Manage companies, plans, features, subscriptions, SaaS billing"),
                new Tag().name("06 Admin - Master Data Management").description("Departments, service masters, blood groups, genders, diagnosis masters"),
                new Tag().name("07 Admin - Doctor Management").description("Doctor profiles, schedules, fees, leaves, blocked slots"),
                new Tag().name("08 Admin - Audit & Monitoring").description("Audit logs, login audits, break-glass access"),
                new Tag().name("09 Admin - Reports & Analytics").description("System reports, occupancy, financial, clinical reports"),

                // ==================== NURSE WORKFLOW ====================
                new Tag().name("01 Nurse - Authentication").description("Nurse login, logout, session management"),
                new Tag().name("02 Nurse - Patient Vitals").description("Record, view, update patient vitals"),
                new Tag().name("03 Nurse - IPD Patient Care").description("Manage admitted patients, admissions, discharges, bed transfers"),
                new Tag().name("04 Nurse - Medication Administration").description("Administer medications, view prescriptions"),
                new Tag().name("05 Nurse - Lab & Radiology").description("Collect samples, view results, manage radiology studies"),
                new Tag().name("06 Nurse - Clinical Notes").description("View and create clinical notes for consultations"),
                new Tag().name("07 Nurse - Notifications & Tasks").description("View notifications, task assignments"),

                // ==================== LAB TECHNICIAN WORKFLOW ====================
                new Tag().name("01 Lab Technician - Authentication").description("Lab technician login, logout, session management"),
                new Tag().name("02 Lab Technician - Sample Management").description("Receive, reject, collect, manage lab samples"),
                new Tag().name("03 Lab Technician - Test Results").description("Enter, amend, verify, finalize lab results"),
                new Tag().name("04 Lab Technician - Reports").description("Generate, amend, finalize lab reports"),
                new Tag().name("05 Lab Technician - Test Masters").description("Manage lab test masters, sample types"),
                new Tag().name("06 Lab Technician - Orders").description("View and manage lab orders"),

                // ==================== RADIOLOGIST WORKFLOW ====================
                new Tag().name("01 Radiologist - Authentication").description("Radiologist login, logout, session management"),
                new Tag().name("02 Radiologist - Study Management").description("View, start, complete radiology studies"),
                new Tag().name("03 Radiologist - Report Management").description("Create, update, amend, finalize radiology reports"),
                new Tag().name("04 Radiologist - PACS Integration").description("Register, sync, view DICOM studies via PACS"),
                new Tag().name("05 Radiologist - Procedures & Modalities").description("Manage radiology procedures, categories, modalities"),
                new Tag().name("06 Radiologist - Orders").description("View and manage radiology orders"),

                // ==================== SHARED/COMMON ====================
                new Tag().name("Shared - Authentication").description("Common auth endpoints: login, refresh, forgot/reset password, MFA"),
                new Tag().name("Shared - User Profile (Me)").description("Current user profile, permissions, features, branches"),
                new Tag().name("Shared - Notifications").description("View, send, dispatch, mark read notifications"),
                new Tag().name("Shared - Documents").description("Upload, download, version, archive documents"),
                new Tag().name("Shared - Reports").description("Report definitions, run reports, exports"),
                new Tag().name("Shared - Webhooks").description("Payment and PACS webhook endpoints"),
                new Tag().name("Shared - Emergency Access").description("Break-glass emergency access grants")
        );
    }

    @Bean
    OpenApiCustomizer hmsSecurityAndErrors() {
        return api -> {
            if (api.getComponents() == null) {
                api.setComponents(new Components());
            }
            ModelConverters.getInstance().read(ApiErrorResponse.class).forEach(api.getComponents()::addSchemas);
            ModelConverters.getInstance().read(ApiError.class).forEach(api.getComponents()::addSchemas);
            api.getPaths().forEach((path, item) -> item.readOperations().forEach(operation -> {
            if (operation.getSummary() == null || operation.getSummary().isBlank()) {
                operation.setSummary("API operation for " + path);
            }
            if (operation.getDescription() == null || operation.getDescription().isBlank()) {
                operation.setDescription("Performs the documented workflow for " + path + ".");
            }
            String scheme = PUBLIC.contains(path) ? null : path.startsWith("/api/v1/webhooks/")
                    ? "webhookSignature" : path.startsWith("/api/v1/portal/") ? "portalSession" : "staffJwt";
            operation.setSecurity(scheme == null ? List.of() : List.of(new SecurityRequirement().addList(scheme)));
            if (operation.getParameters() != null) {
                operation.getParameters().removeIf(parameter -> "requestId".equals(parameter.getName())
                        || ("header".equals(parameter.getIn())
                        && "Authorization".equalsIgnoreCase(parameter.getName())));
                operation.getParameters().stream().filter(parameter -> parameter.getName().startsWith("X-Webhook-"))
                        .forEach(parameter -> parameter.setRequired(true));
            }
            Map.of("400", "Invalid request or validation failure", "401", "Authentication missing or invalid",
                    "403", "Permission, tenant or feature access denied", "404", "Resource not found",
                    "409", "Conflict or invalid state transition", "422", "Business rule violation",
                    "429", "Rate limit exceeded", "500", "Unexpected server error", "503", "External service unavailable")
                    .forEach((status, description) -> operation.getResponses().addApiResponse(status,
                            new ApiResponse().description(description).content(new Content().addMediaType("application/json",
                                    new MediaType().schema(new Schema<>().$ref("#/components/schemas/ApiErrorResponse"))
                                            .example(Map.of("success", false, "error", Map.of("code", errorCode(status),
                                                    "message", description, "details", List.of()),
                                                    "timestamp", "2030-01-01T00:00:00Z", "requestId", "example-request-id"))))));
            }));
        };
    }

    private static String errorCode(String status) {
        return switch (status) {
            case "400" -> "VALIDATION_ERROR";
            case "401" -> "UNAUTHORIZED";
            case "403" -> "FORBIDDEN";
            case "404" -> "RESOURCE_NOT_FOUND";
            case "409" -> "CONFLICT";
            case "422" -> "BUSINESS_RULE_VIOLATION";
            case "429" -> "RATE_LIMIT_EXCEEDED";
            case "503" -> "EXTERNAL_SERVICE_UNAVAILABLE";
            default -> "INTERNAL_SERVER_ERROR";
        };
    }
}
