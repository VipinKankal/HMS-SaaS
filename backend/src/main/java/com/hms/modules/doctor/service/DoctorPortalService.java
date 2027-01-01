package com.hms.modules.doctor.service;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.time.LocalDate;
import java.time.ZoneId;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.modules.appointment.dto.response.AppointmentResponse;
import com.hms.modules.appointment.service.AppointmentService;
import com.hms.modules.doctor.dto.response.DoctorPortalDiagnosticResponse;
import com.hms.modules.doctor.dto.response.DoctorPortalDiagnosticsPageResponse;
import com.hms.modules.doctor.dto.response.DoctorPortalDashboardSummaryResponse;
import com.hms.modules.doctor.dto.response.DoctorPortalPatientResponse;
import com.hms.modules.audit.service.AuditService;
import com.hms.security.AuthorizationService;

@Service
public class DoctorPortalService {

    private static final int PAGE_SIZE = 7;
    private static final String PATIENT_PAGE_CTE = """
            WITH assigned AS (
                SELECT DISTINCT ON (a.patient_id)
                       p.uhid,
                       p.id AS patient_id,
                       concat_ws(' ', p.first_name, p.middle_name, p.last_name) AS full_name,
                       coalesce(date_part('year', age(current_date, p.date_of_birth))::int,
                                p.estimated_age_years) AS patient_age,
                       coalesce(gm.name, gm.code, '—') AS patient_gender,
                       coalesce(contact.contact_value, '') AS phone,
                       d.name AS department,
                       a.scheduled_start_at AS last_visit,
                       p.status,
                       EXISTS (
                           SELECT 1
                           FROM opd_visits followup_visit
                           JOIN consultations followup_consultation
                             ON followup_consultation.opd_visit_id = followup_visit.id
                           WHERE followup_visit.patient_id = p.id
                             AND followup_visit.organization_id = a.organization_id
                             AND followup_visit.branch_id = a.branch_id
                             AND followup_visit.doctor_id = portal_doctor.user_id
                             AND followup_consultation.status = 'COMPLETED'
                             AND followup_consultation.follow_up_required = true
                             AND followup_consultation.follow_up_date <=
                                 (CURRENT_TIMESTAMP AT TIME ZONE coalesce(branch.timezone, 'UTC'))::date
                       ) AS follow_up_due,
                       EXISTS (
                           SELECT 1
                           FROM opd_visits monthly_visit
                           WHERE monthly_visit.patient_id = p.id
                             AND monthly_visit.organization_id = a.organization_id
                             AND monthly_visit.branch_id = a.branch_id
                             AND monthly_visit.doctor_id = portal_doctor.user_id
                             AND monthly_visit.status IN ('WAITING', 'IN_CONSULTATION', 'COMPLETED')
                             AND monthly_visit.created_at >=
                                 (date_trunc('month',
                                     CURRENT_TIMESTAMP AT TIME ZONE coalesce(branch.timezone, 'UTC'))
                                     AT TIME ZONE coalesce(branch.timezone, 'UTC'))
                             AND monthly_visit.created_at <
                                 ((date_trunc('month',
                                     CURRENT_TIMESTAMP AT TIME ZONE coalesce(branch.timezone, 'UTC'))
                                     + interval '1 month') AT TIME ZONE coalesce(branch.timezone, 'UTC'))
                       ) AS visited_this_month
                FROM appointments a
                JOIN patients p ON p.id = a.patient_id AND p.organization_id = a.organization_id
                LEFT JOIN gender_masters gm ON gm.id = p.gender_id
                LEFT JOIN departments d ON d.id = a.department_id
                LEFT JOIN doctor_profiles portal_doctor ON portal_doctor.id = a.doctor_id
                LEFT JOIN branches branch ON branch.id = a.branch_id
                LEFT JOIN LATERAL (
                    SELECT c.contact_value
                    FROM patient_contacts c
                    WHERE c.patient_id = p.id
                      AND upper(c.contact_type) IN ('PHONE', 'MOBILE')
                    ORDER BY c.is_primary DESC NULLS LAST, c.created_at DESC NULLS LAST
                    LIMIT 1
                ) contact ON true
                WHERE a.organization_id = ?
                  AND a.branch_id = ?
                  AND a.doctor_id = ?
                  AND a.patient_id IS NOT NULL
                ORDER BY a.patient_id, a.scheduled_start_at DESC NULLS LAST,
                         a.updated_at DESC NULLS LAST, a.id DESC
            )
            """;
    private static final String DIAGNOSTIC_PAGE_CTE = """
            WITH viewer AS (
                SELECT id AS doctor_id FROM doctor_profiles WHERE user_id = ? AND status = 'ACTIVE'
            ),
            records AS (
                SELECT concat('LAB:', loi.id) AS id,
                       coalesce(nullif(loi.test_name_snapshot, ''), lo.order_number, 'Lab order') AS name,
                       'PATHOLOGY' AS department,
                       CASE WHEN ? THEN
                           CASE
                               WHEN lrep.finalized_at IS NOT NULL OR lr.finalized_at IS NOT NULL
                                 OR upper(coalesce(lrep.status, '')) IN ('FINALIZED', 'AMENDED', 'COMPLETED')
                                 OR upper(coalesce(lr.status, '')) IN ('FINALIZED', 'AMENDED', 'COMPLETED')
                               THEN coalesce(nullif(lr.result_summary, ''),
                                              nullif(result_values.summary, ''),
                                              'No result details available.')
                               ELSE 'Pending validation'
                           END
                           ELSE NULL
                       END AS result,
                       CASE
                           WHEN lrep.finalized_at IS NOT NULL OR lr.finalized_at IS NOT NULL
                             OR upper(coalesce(lrep.status, '')) IN ('FINALIZED', 'AMENDED', 'COMPLETED')
                             OR upper(coalesce(lr.status, '')) IN ('FINALIZED', 'AMENDED', 'COMPLETED')
                           THEN 'Completed' ELSE 'Pending'
                       END AS status,
                       coalesce(lrep.amended_at, lrep.finalized_at, lrep.generated_at, lr.finalized_at,
                                lr.amended_at, lr.entered_at,
                                lo.ordered_at, lo.created_at) AS record_date,
                       p.id AS patient_id,
                       concat_ws(' ', p.first_name, p.middle_name, p.last_name) AS patient_name,
                       p.uhid AS patient_mrn,
                       coalesce(date_part('year', age(current_date, p.date_of_birth))::int,
                                p.estimated_age_years) AS patient_age,
                       coalesce(gm.name, gm.code, '—') AS patient_gender,
                       lrep.id AS report_id,
                       CASE
                           WHEN lrep.finalized_at IS NOT NULL
                             OR upper(coalesce(lrep.status, '')) IN ('FINALIZED', 'AMENDED', 'COMPLETED')
                           THEN lrep.id
                       END AS finalized_report_id,
                       lo.id AS order_id,
                       ordering_doctor.doctor_id AS ordering_doctor_id,
                       coalesce(ordering_doctor.doctor_name, 'Unknown/external') AS ordering_doctor_name,
                       coalesce(ordering_doctor.doctor_id <> (SELECT doctor_id FROM viewer), true)
                           AS cross_doctor
                FROM lab_orders lo
                JOIN lab_order_items loi ON loi.lab_order_id = lo.id
                JOIN patients p ON p.id = lo.patient_id AND p.organization_id = lo.organization_id
                LEFT JOIN gender_masters gm ON gm.id = p.gender_id
                LEFT JOIN LATERAL (
                    SELECT r.id, r.status, r.result_summary, r.entered_at,
                           r.finalized_at, r.amended_at
                    FROM lab_results r
                    WHERE r.lab_order_item_id = loi.id
                    ORDER BY coalesce(r.finalized_at, r.entered_at, r.created_at) DESC NULLS LAST,
                             r.id DESC
                    LIMIT 1
                ) lr ON true
                LEFT JOIN LATERAL (
                    SELECT string_agg(
                               concat_ws(': ', v.parameter_name,
                                         coalesce(v.value_text, v.numeric_value::text)),
                               '; ' ORDER BY v.sequence_number
                           ) AS summary
                    FROM lab_result_values v
                    WHERE v.lab_result_id = lr.id
                ) result_values ON true
                LEFT JOIN LATERAL (
                    SELECT r.id, r.status, r.finalized_at, r.amended_at, r.generated_at
                    FROM lab_reports r
                    WHERE r.lab_order_id = lo.id
                    ORDER BY coalesce(r.amended_at, r.finalized_at, r.generated_at, r.created_at) DESC NULLS LAST,
                             r.id DESC
                    LIMIT 1
                ) lrep ON true
                LEFT JOIN opd_visits diagnostic_visit
                  ON diagnostic_visit.id = lo.opd_visit_id
                 AND diagnostic_visit.organization_id = lo.organization_id
                 AND diagnostic_visit.branch_id = lo.branch_id
                 AND diagnostic_visit.patient_id = lo.patient_id
                LEFT JOIN appointments linked_appointment
                  ON linked_appointment.id = diagnostic_visit.appointment_id
                 AND linked_appointment.organization_id = lo.organization_id
                 AND linked_appointment.branch_id = lo.branch_id
                 AND linked_appointment.patient_id = lo.patient_id
                LEFT JOIN LATERAL (
                    SELECT dp.id AS doctor_id, concat_ws(' ', u.first_name, u.last_name) AS doctor_name
                    FROM doctor_profiles dp
                    JOIN users u ON u.id = dp.user_id
                    WHERE dp.user_id = lo.ordered_by OR dp.id = lo.ordered_by
                       OR (lo.ordered_by IS NULL
                           AND (dp.id = diagnostic_visit.doctor_id
                                OR dp.id = linked_appointment.doctor_id))
                    ORDER BY CASE
                        WHEN dp.user_id = lo.ordered_by THEN 1
                        WHEN dp.id = lo.ordered_by THEN 2
                        WHEN dp.id = diagnostic_visit.doctor_id THEN 3
                        WHEN dp.id = linked_appointment.doctor_id THEN 4
                        ELSE 5
                    END
                    LIMIT 1
                ) ordering_doctor ON true
                WHERE lo.organization_id = ?
                  AND lo.branch_id = ?
                  AND (? = 'ALL_BRANCH' OR lo.ordered_by = ?
                       OR lo.ordered_by = (SELECT doctor_id FROM viewer)
                       OR ordering_doctor.doctor_id = (SELECT doctor_id FROM viewer)
                       OR diagnostic_visit.doctor_id = (SELECT doctor_id FROM viewer)
                       OR linked_appointment.doctor_id = (SELECT doctor_id FROM viewer))
                  AND upper(coalesce(lo.status, '')) NOT IN ('CANCELLED', 'CANCELED')

                UNION ALL

                SELECT concat('RAD:', coalesce(rs.id, ro.id)) AS id,
                       coalesce(rp.name, 'Radiology study') AS name,
                       'RADIOLOGY' AS department,
                       CASE WHEN ? THEN
                           CASE
                               WHEN rr.finalized_at IS NOT NULL OR rr.amended_at IS NOT NULL
                                 OR upper(coalesce(rr.status, '')) IN ('FINALIZED', 'AMENDED', 'COMPLETED')
                               THEN coalesce(nullif(rr.impression, ''), nullif(rr.findings, ''),
                                             'No result details available.')
                               ELSE 'Pending validation'
                           END
                           ELSE NULL
                       END AS result,
                       CASE
                           WHEN rr.finalized_at IS NOT NULL OR rr.amended_at IS NOT NULL
                             OR upper(coalesce(rr.status, '')) IN ('FINALIZED', 'AMENDED', 'COMPLETED')
                           THEN 'Completed' ELSE 'Pending'
                       END AS status,
                       coalesce(rr.amended_at, rr.finalized_at, rr.preliminary_at,
                                rs.completed_at, rs.performed_at,
                                ro.ordered_at, ro.created_at) AS record_date,
                       p.id AS patient_id,
                       concat_ws(' ', p.first_name, p.middle_name, p.last_name) AS patient_name,
                       p.uhid AS patient_mrn,
                       coalesce(date_part('year', age(current_date, p.date_of_birth))::int,
                                p.estimated_age_years) AS patient_age,
                       coalesce(gm.name, gm.code, '—') AS patient_gender,
                       rr.id AS report_id,
                       CASE
                           WHEN rr.finalized_at IS NOT NULL OR rr.amended_at IS NOT NULL
                             OR upper(coalesce(rr.status, '')) IN ('FINALIZED', 'AMENDED', 'COMPLETED')
                           THEN rr.id
                       END AS finalized_report_id,
                       ro.id AS order_id,
                       ordering_doctor.doctor_id AS ordering_doctor_id,
                       coalesce(ordering_doctor.doctor_name, 'Unknown/external') AS ordering_doctor_name,
                       coalesce(ordering_doctor.doctor_id <> (SELECT doctor_id FROM viewer), true)
                           AS cross_doctor
                FROM radiology_orders ro
                LEFT JOIN radiology_studies rs ON rs.radiology_order_id = ro.id
                JOIN radiology_procedures rp ON rp.id = ro.procedure_id
                JOIN patients p ON p.id = ro.patient_id AND p.organization_id = ro.organization_id
                LEFT JOIN gender_masters gm ON gm.id = p.gender_id
                LEFT JOIN LATERAL (
                    SELECT r.id, r.impression, r.findings, r.status, r.preliminary_at,
                           r.finalized_at, r.amended_at
                    FROM radiology_reports r
                    WHERE r.radiology_study_id = rs.id
                    ORDER BY coalesce(r.amended_at, r.finalized_at, r.preliminary_at, r.created_at) DESC NULLS LAST,
                             r.id DESC
                    LIMIT 1
                ) rr ON true
                LEFT JOIN opd_visits diagnostic_visit
                  ON diagnostic_visit.id = ro.opd_visit_id
                 AND diagnostic_visit.organization_id = ro.organization_id
                 AND diagnostic_visit.branch_id = ro.branch_id
                 AND diagnostic_visit.patient_id = ro.patient_id
                LEFT JOIN appointments linked_appointment
                  ON linked_appointment.id = diagnostic_visit.appointment_id
                 AND linked_appointment.organization_id = ro.organization_id
                 AND linked_appointment.branch_id = ro.branch_id
                 AND linked_appointment.patient_id = ro.patient_id
                LEFT JOIN LATERAL (
                    SELECT dp.id AS doctor_id, concat_ws(' ', u.first_name, u.last_name) AS doctor_name
                    FROM doctor_profiles dp
                    JOIN users u ON u.id = dp.user_id
                    WHERE dp.user_id = ro.ordered_by OR dp.id = ro.ordered_by
                       OR (ro.ordered_by IS NULL
                           AND (dp.id = diagnostic_visit.doctor_id
                                OR dp.id = linked_appointment.doctor_id))
                    ORDER BY CASE
                        WHEN dp.user_id = ro.ordered_by THEN 1
                        WHEN dp.id = ro.ordered_by THEN 2
                        WHEN dp.id = diagnostic_visit.doctor_id THEN 3
                        WHEN dp.id = linked_appointment.doctor_id THEN 4
                        ELSE 5
                    END
                    LIMIT 1
                ) ordering_doctor ON true
                WHERE ro.organization_id = ?
                  AND ro.branch_id = ?
                  AND (? = 'ALL_BRANCH' OR ro.ordered_by = ?
                       OR ro.ordered_by = (SELECT doctor_id FROM viewer)
                       OR ordering_doctor.doctor_id = (SELECT doctor_id FROM viewer)
                       OR diagnostic_visit.doctor_id = (SELECT doctor_id FROM viewer)
                       OR linked_appointment.doctor_id = (SELECT doctor_id FROM viewer))
                  AND upper(coalesce(ro.status, '')) NOT IN ('CANCELLED', 'CANCELED')
            )
            """;
    private static final String DIAGNOSTIC_FILTER_CTE = """
            , filtered_records AS (
                SELECT * FROM records
                WHERE (CAST(? AS text) IS NULL OR department = ?)
            ),
            matching_patients AS (
                SELECT DISTINCT patient_id
                FROM filtered_records
                WHERE (CAST(? AS text) IS NULL
                       OR lower(patient_name) LIKE ?
                       OR lower(coalesce(patient_mrn, '')) LIKE ?
                       OR lower(name) LIKE ?
                       OR lower(result) LIKE ?)
            ),
            diagnostic_counts AS (
                SELECT patient_id,
                       count(*) AS record_count,
                       count(DISTINCT finalized_report_id) AS report_count
                FROM filtered_records
                GROUP BY patient_id
            ),
            ranked_records AS (
                SELECT filtered_records.*,
                       diagnostic_counts.record_count,
                       diagnostic_counts.report_count,
                       row_number() OVER (
                           PARTITION BY filtered_records.patient_id
                           ORDER BY record_date DESC NULLS LAST, id DESC
                       ) AS patient_row
                FROM filtered_records
                JOIN matching_patients USING (patient_id)
                JOIN diagnostic_counts USING (patient_id)
            )
            """;

    private final JdbcTemplate jdbc;
    private final AuthorizationService authorization;
    private final AppointmentService appointments;
    private final AuditService audit;

    public DoctorPortalService(
            JdbcTemplate jdbc,
            AuthorizationService authorization,
            AppointmentService appointments,
            AuditService audit) {
        this.jdbc = jdbc;
        this.authorization = authorization;
        this.appointments = appointments;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public PageResponse<AppointmentResponse> listAppointments(
            int page, int size, String status, String consultationType, String query) {
        requireDoctorPermission("APPOINTMENT_VIEW");
        return appointments.list(null, null, status, null, null, null, page,
                boundedPageSize(size), query, consultationType);
    }

    @Transactional(readOnly = true)
    public DoctorPortalDashboardSummaryResponse dashboardSummary() {
        requireDoctorPermission("APPOINTMENT_VIEW");
        UUID organizationId = authorization.requireOrganizationId();
        UUID branchId = authorization.requireBranchId();
        UUID doctorId = requireDoctorId();
        UUID userId = authorization.currentUserId();
        String timezoneName = jdbc.queryForObject(
                "SELECT timezone FROM branches WHERE id = ?", String.class, branchId);
        ZoneId zone = ZoneId.of(timezoneName == null || timezoneName.isBlank() ? "UTC" : timezoneName);
        var counts = jdbc.queryForMap("""
                SELECT count(DISTINCT patient_id) AS assigned_patients,
                       count(*) AS appointments,
                       count(*) FILTER (WHERE status IN ('CHECKED_IN', 'WAITING', 'IN_CONSULTATION'))
                           AS pending_consults
                FROM appointments
                WHERE organization_id = ? AND branch_id = ? AND doctor_id = ?
                """, organizationId, branchId, doctorId);
        LocalDate today = LocalDate.now(zone);
        long completedToday = jdbc.queryForObject("""
                SELECT count(*)
                FROM opd_visits
                WHERE organization_id = ? AND branch_id = ? AND doctor_id = ?
                  AND status = 'COMPLETED'
                  AND completed_at >= ? AND completed_at < ?
                """, Long.class, organizationId, branchId, userId,
                today.atStartOfDay(zone).toOffsetDateTime(),
                today.plusDays(1).atStartOfDay(zone).toOffsetDateTime());
        return new DoctorPortalDashboardSummaryResponse(
                ((Number) counts.get("assigned_patients")).longValue(),
                ((Number) counts.get("appointments")).longValue(),
                ((Number) counts.get("pending_consults")).longValue(),
                completedToday,
                zone.getId());
    }

    @Transactional(readOnly = true)
    public PageResponse<DoctorPortalPatientResponse> listPatients(
            int page, int size, String query) {
        return listPatients(page, size, query, "ALL");
    }

    @Transactional(readOnly = true)
    public PageResponse<DoctorPortalPatientResponse> listPatients(
            int page, int size, String query, String status) {
        requireDoctorPermission("APPOINTMENT_VIEW");
        UUID doctorId = requireDoctorId();
        UUID organizationId = authorization.requireOrganizationId();
        UUID branchId = authorization.requireBranchId();
        String normalizedStatus = status == null || status.isBlank()
                ? "ALL" : status.trim().toUpperCase(Locale.ROOT);
        if (!List.of("ALL", "FOLLOW_UP_DUE", "VISITED_THIS_MONTH").contains(normalizedStatus)) {
            throw new BusinessValidationException("INVALID_PATIENT_FILTER",
                    "Patient filter must be ALL, FOLLOW_UP_DUE, or VISITED_THIS_MONTH");
        }
        var pageable = PageRequests.of(page, boundedPageSize(size));
        String normalizedQuery = query == null || query.isBlank()
                ? null : query.trim().toLowerCase(Locale.ROOT);
        String queryPattern = normalizedQuery == null ? null : "%" + normalizedQuery + "%";
        long total = jdbc.queryForObject(
                PATIENT_PAGE_CTE + """
                        SELECT count(*) FROM assigned
                        WHERE (? = 'ALL'
                               OR (? = 'FOLLOW_UP_DUE' AND follow_up_due)
                               OR (? = 'VISITED_THIS_MONTH' AND visited_this_month))
                          AND (CAST(? AS text) IS NULL
                               OR lower(concat_ws(' ', uhid, full_name, phone, department)) LIKE ?)
                        """,
                Long.class, organizationId, branchId, doctorId,
                normalizedStatus, normalizedStatus, normalizedStatus, normalizedQuery, queryPattern);
        List<DoctorPortalPatientResponse> content = jdbc.query(
                PATIENT_PAGE_CTE + """
                        SELECT uhid, patient_id, full_name, patient_age, patient_gender, phone,
                               department, last_visit, status
                        FROM assigned
                        WHERE (? = 'ALL'
                               OR (? = 'FOLLOW_UP_DUE' AND follow_up_due)
                               OR (? = 'VISITED_THIS_MONTH' AND visited_this_month))
                          AND (CAST(? AS text) IS NULL
                               OR lower(concat_ws(' ', uhid, full_name, phone, department)) LIKE ?)
                        ORDER BY last_visit DESC NULLS LAST, patient_id
                        OFFSET ? LIMIT ?
                        """,
                (result, rowNumber) -> mapPatient(result),
                organizationId, branchId, doctorId,
                normalizedStatus, normalizedStatus, normalizedStatus, normalizedQuery, queryPattern,
                pageable.getOffset(), pageable.getPageSize());
        return PageResponse.of(content, pageable.getPageNumber(), pageable.getPageSize(), total,
                pageCount(total, pageable.getPageSize()));
    }

    @Transactional(readOnly = true)
    public PageResponse<DoctorPortalDiagnosticResponse> listDiagnostics(
            int page, int size, String department, String query) {
        return listDiagnostics(page, size, department, query, "MY_PATIENTS");
    }

    @Transactional(readOnly = true)
    public PageResponse<DoctorPortalDiagnosticResponse> listDiagnostics(
            int page, int size, String department, String query, String scope) {
        return listDiagnostics(page, size, department, query, scope,
                authorization.hasPermission("LAB_RESULT_VIEW"));
    }

    @Transactional(readOnly = true)
    public DoctorPortalDiagnosticsPageResponse listDiagnosticsPage(
            int page, int size, String department, String query, String scope) {
        boolean canViewResults = authorization.hasPermission("LAB_RESULT_VIEW");
        return new DoctorPortalDiagnosticsPageResponse(
                listDiagnostics(page, size, department, query, scope, canViewResults),
                canViewResults);
    }

    private PageResponse<DoctorPortalDiagnosticResponse> listDiagnostics(
            int page, int size, String department, String query, String scope, boolean canViewResults) {
        requireDoctorPermission("DOCTOR_CLINICAL_RECORD_VIEW");
        UUID organizationId = authorization.requireOrganizationId();
        UUID branchId = authorization.requireBranchId();
        UUID userId = authorization.currentUserId();
        requireDoctorId();
        String normalizedScope = scope == null || scope.isBlank()
                ? "MY_PATIENTS" : scope.trim().toUpperCase(Locale.ROOT);
        if (!List.of("MY_PATIENTS", "ALL_BRANCH").contains(normalizedScope)) {
            throw new BusinessValidationException("INVALID_DIAGNOSTIC_SCOPE",
                    "Diagnostic scope must be MY_PATIENTS or ALL_BRANCH");
        }
        var pageable = PageRequests.of(page, boundedPageSize(size));
        String normalizedDepartment = department == null || department.isBlank()
                || "ALL".equalsIgnoreCase(department)
                ? null : department.trim().toUpperCase(Locale.ROOT);
        if (normalizedDepartment != null
                && !List.of("PATHOLOGY", "RADIOLOGY").contains(normalizedDepartment)) {
            throw new BusinessValidationException("INVALID_DIAGNOSTIC_DEPARTMENT",
                    "Diagnostic department must be PATHOLOGY or RADIOLOGY");
        }
        String normalizedQuery = query == null || query.isBlank()
                ? null : query.trim().toLowerCase(Locale.ROOT);
        String queryPattern = normalizedQuery == null ? null : "%" + normalizedQuery + "%";
        Object[] cteArguments = {
                userId,
                canViewResults,
                organizationId, branchId, normalizedScope, userId,
                canViewResults,
                organizationId, branchId, normalizedScope, userId
        };
        Object[] filterArguments = {
                normalizedDepartment, normalizedDepartment,
                normalizedQuery, queryPattern, queryPattern, queryPattern, queryPattern
        };
        Long total = jdbc.queryForObject(
                DIAGNOSTIC_PAGE_CTE + DIAGNOSTIC_FILTER_CTE
                        + "SELECT count(*) FROM matching_patients",
                Long.class, concat(cteArguments, filterArguments));
        List<DoctorPortalDiagnosticResponse> content = jdbc.query(
                DIAGNOSTIC_PAGE_CTE + DIAGNOSTIC_FILTER_CTE + """
                        SELECT patient_id::text AS id, patient_id, patient_name, patient_mrn,
                               patient_age, patient_gender, name AS latest_test,
                               department, result AS latest_result, status,
                               record_date AS latest_report_date, record_count, report_count,
                               report_id, order_id, ordering_doctor_id, ordering_doctor_name,
                               cross_doctor
                        FROM ranked_records
                        WHERE patient_row = 1
                        ORDER BY latest_report_date DESC NULLS LAST, patient_id
                        OFFSET ? LIMIT ?
                        """,
                (result, rowNumber) -> mapDiagnostic(result),
                concat(cteArguments, filterArguments, new Object[] {
                        pageable.getOffset(), pageable.getPageSize()
                }));
        long recordCount = total == null ? 0 : total;
        return PageResponse.of(content, pageable.getPageNumber(), pageable.getPageSize(),
                recordCount, pageCount(recordCount, pageable.getPageSize()));
    }

    @Transactional
    public void recordDiagnosticView(
            UUID patientId, UUID reportId, UUID orderId, String department) {
        requireDoctorPermission("DOCTOR_CLINICAL_RECORD_VIEW");
        UUID organizationId = authorization.requireOrganizationId();
        UUID branchId = authorization.requireBranchId();
        UUID doctorId = requireDoctorId();
        String normalizedDepartment = department == null ? "" : department.toUpperCase(Locale.ROOT);
        if (!List.of("PATHOLOGY", "RADIOLOGY").contains(normalizedDepartment)) {
            throw new BusinessValidationException("INVALID_DIAGNOSTIC_DEPARTMENT",
                    "Diagnostic department must be PATHOLOGY or RADIOLOGY");
        }
        var targets = jdbc.query(DIAGNOSTIC_ACCESS_SQL,
                (result, rowNumber) -> new DiagnosticAccessTarget(
                        result.getObject("patient_id", UUID.class),
                        result.getObject("report_id", UUID.class),
                        result.getObject("order_id", UUID.class),
                        result.getObject("ordering_doctor_id", UUID.class),
                        result.getString("ordering_doctor_name"),
                        result.getString("department")),
                reportId, reportId,
                orderId, patientId, organizationId, branchId,
                reportId, reportId,
                orderId, patientId, organizationId, branchId,
                reportId, reportId, normalizedDepartment);
        DiagnosticAccessTarget target = targets.stream().findFirst().orElseThrow(() ->
                new ResourceNotFoundException("DIAGNOSTIC_REPORT_NOT_FOUND",
                        "Diagnostic report was not found in the active branch"));
        if (target.orderingDoctorId() != null && target.orderingDoctorId().equals(doctorId)) {
            return;
        }
        var user = authorization.currentUser();
        if (user.sessionId() == null) {
            throw new BusinessValidationException("AUDIT_SESSION_REQUIRED",
                    "An authenticated session is required to audit diagnostic report access");
        }
        UUID auditEntityId = target.reportId() == null ? target.orderId() : target.reportId();
        String entityType = target.department() + (target.reportId() == null ? "_ORDER" : "_REPORT");
        audit.recordCrossDoctorReportView(
                entityType, auditEntityId, target.patientId(), target.reportId(), target.orderId(),
                target.orderingDoctorId(), doctorId, organizationId, branchId, user.sessionId());
    }

    private static final String DIAGNOSTIC_ACCESS_SQL = """
            SELECT patient_id, report_id, order_id, ordering_doctor_id, ordering_doctor_name, department
            FROM (
                SELECT lo.patient_id, latest_report.id AS report_id, lo.id AS order_id,
                       ordering_doctor.doctor_id AS ordering_doctor_id,
                       coalesce(ordering_doctor.doctor_name, 'Unknown/external') AS ordering_doctor_name,
                       'PATHOLOGY' AS department
                FROM lab_orders lo
                LEFT JOIN LATERAL (
                    SELECT r.id
                    FROM lab_reports r
                    WHERE r.lab_order_id = lo.id
                      AND (CAST(? AS uuid) IS NULL OR r.id = ?)
                    ORDER BY coalesce(r.amended_at, r.finalized_at, r.generated_at, r.created_at) DESC NULLS LAST,
                             r.id DESC
                    LIMIT 1
                ) latest_report ON true
                LEFT JOIN opd_visits diagnostic_visit
                  ON diagnostic_visit.id = lo.opd_visit_id
                 AND diagnostic_visit.organization_id = lo.organization_id
                 AND diagnostic_visit.branch_id = lo.branch_id
                 AND diagnostic_visit.patient_id = lo.patient_id
                LEFT JOIN appointments linked_appointment
                  ON linked_appointment.id = diagnostic_visit.appointment_id
                 AND linked_appointment.organization_id = lo.organization_id
                 AND linked_appointment.branch_id = lo.branch_id
                 AND linked_appointment.patient_id = lo.patient_id
                LEFT JOIN LATERAL (
                    SELECT dp.id AS doctor_id, concat_ws(' ', u.first_name, u.last_name) AS doctor_name
                    FROM doctor_profiles dp
                    JOIN users u ON u.id = dp.user_id
                    WHERE dp.user_id = lo.ordered_by OR dp.id = lo.ordered_by
                       OR (lo.ordered_by IS NULL
                           AND (dp.id = diagnostic_visit.doctor_id
                                OR dp.id = linked_appointment.doctor_id))
                    ORDER BY CASE
                        WHEN dp.user_id = lo.ordered_by THEN 1
                        WHEN dp.id = lo.ordered_by THEN 2
                        WHEN dp.id = diagnostic_visit.doctor_id THEN 3
                        WHEN dp.id = linked_appointment.doctor_id THEN 4
                        ELSE 5
                    END
                    LIMIT 1
                ) ordering_doctor ON true
                WHERE lo.id = ? AND lo.patient_id = ?
                  AND lo.organization_id = ? AND lo.branch_id = ?

                UNION ALL

                SELECT ro.patient_id, latest_report.id AS report_id, ro.id AS order_id,
                       ordering_doctor.doctor_id AS ordering_doctor_id,
                       coalesce(ordering_doctor.doctor_name, 'Unknown/external') AS ordering_doctor_name,
                       'RADIOLOGY' AS department
                FROM radiology_orders ro
                LEFT JOIN LATERAL (
                    SELECT r.id
                    FROM radiology_reports r
                    JOIN radiology_studies rs ON rs.id = r.radiology_study_id
                    WHERE rs.radiology_order_id = ro.id
                      AND (CAST(? AS uuid) IS NULL OR r.id = ?)
                    ORDER BY coalesce(r.amended_at, r.finalized_at, r.preliminary_at, r.created_at) DESC NULLS LAST,
                             r.id DESC
                    LIMIT 1
                ) latest_report ON true
                LEFT JOIN opd_visits diagnostic_visit
                  ON diagnostic_visit.id = ro.opd_visit_id
                 AND diagnostic_visit.organization_id = ro.organization_id
                 AND diagnostic_visit.branch_id = ro.branch_id
                 AND diagnostic_visit.patient_id = ro.patient_id
                LEFT JOIN appointments linked_appointment
                  ON linked_appointment.id = diagnostic_visit.appointment_id
                 AND linked_appointment.organization_id = ro.organization_id
                 AND linked_appointment.branch_id = ro.branch_id
                 AND linked_appointment.patient_id = ro.patient_id
                LEFT JOIN LATERAL (
                    SELECT dp.id AS doctor_id, concat_ws(' ', u.first_name, u.last_name) AS doctor_name
                    FROM doctor_profiles dp
                    JOIN users u ON u.id = dp.user_id
                    WHERE dp.user_id = ro.ordered_by OR dp.id = ro.ordered_by
                       OR (ro.ordered_by IS NULL
                           AND (dp.id = diagnostic_visit.doctor_id
                                OR dp.id = linked_appointment.doctor_id))
                    ORDER BY CASE
                        WHEN dp.user_id = ro.ordered_by THEN 1
                        WHEN dp.id = ro.ordered_by THEN 2
                        WHEN dp.id = diagnostic_visit.doctor_id THEN 3
                        WHEN dp.id = linked_appointment.doctor_id THEN 4
                        ELSE 5
                    END
                    LIMIT 1
                ) ordering_doctor ON true
                WHERE ro.id = ? AND ro.patient_id = ?
                  AND ro.organization_id = ? AND ro.branch_id = ?
            ) records
            WHERE (CAST(? AS uuid) IS NULL OR report_id = ?)
              AND department = ?
            """;

    private void requireDoctorPermission(String permission) {
        authorization.requireRole("DOCTOR");
        authorization.requirePermission(permission);
    }

    private UUID requireDoctorId() {
        return appointments.resolveCurrentDoctorProfileId();
    }

    private static DoctorPortalPatientResponse mapPatient(ResultSet result) throws SQLException {
        return new DoctorPortalPatientResponse(
                result.getString("uhid"),
                result.getObject("patient_id", UUID.class),
                result.getString("full_name"),
                integer(result, "patient_age"),
                result.getString("patient_gender"),
                result.getString("phone"),
                result.getString("department"),
                instant(result, "last_visit"),
                result.getString("status"));
    }

    private static DoctorPortalDiagnosticResponse mapDiagnostic(ResultSet result) throws SQLException {
        return new DoctorPortalDiagnosticResponse(
                result.getString("id"),
                result.getObject("patient_id", UUID.class),
                result.getString("patient_name"),
                result.getString("patient_mrn"),
                integer(result, "patient_age"),
                result.getString("patient_gender"),
                result.getString("latest_test"),
                result.getString("department"),
                result.getString("latest_result"),
                result.getString("status"),
                instant(result, "latest_report_date"),
                result.getLong("record_count"),
                result.getLong("report_count"),
                result.getObject("report_id", UUID.class),
                result.getObject("order_id", UUID.class),
                result.getObject("ordering_doctor_id", UUID.class),
                result.getString("ordering_doctor_name"),
                result.getBoolean("cross_doctor"));
    }

    private record DiagnosticAccessTarget(
            UUID patientId,
            UUID reportId,
            UUID orderId,
            UUID orderingDoctorId,
            String orderingDoctorName,
            String department) {}

    private static Integer integer(ResultSet result, String column) throws SQLException {
        Number value = (Number) result.getObject(column);
        return value == null ? null : value.intValue();
    }

    private static java.time.Instant instant(ResultSet result, String column) throws SQLException {
        Timestamp value = result.getTimestamp(column);
        return value == null ? null : value.toInstant();
    }

    private static int boundedPageSize(int size) {
        return Math.min(size <= 0 ? PAGE_SIZE : size, PAGE_SIZE);
    }

    private static int pageCount(long total, int size) {
        return total == 0 ? 0 : (int) ((total + size - 1) / size);
    }

    private static Object[] concat(Object[]... arrays) {
        return java.util.Arrays.stream(arrays).flatMap(java.util.Arrays::stream).toArray();
    }
}
