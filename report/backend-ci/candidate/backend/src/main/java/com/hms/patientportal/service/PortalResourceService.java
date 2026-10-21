package com.hms.modules.patientportal.service;

import org.springframework.data.domain.PageImpl;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.modules.patientportal.entity.PortalSession;
/** Explicit column projections: credentials, gateway payloads and PACS credentials never leave the server. */
@Service
public class PortalResourceService {
    private final JdbcTemplate jdbc;

    public PortalResourceService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public enum Resource {
        LAB_REPORTS("r.id, r.report_number, r.status, r.finalized_at, r.document_id",
                "lab_reports r join lab_orders o on o.id = r.lab_order_id",
                "o.patient_id = ? and o.organization_id = ? and r.status in ('FINALIZED','AMENDED')"),
        RADIOLOGY_REPORTS("r.id, r.report_number, r.findings, r.impression, r.status, r.finalized_at, r.document_id",
                "radiology_reports r join radiology_studies s on s.id = r.radiology_study_id join radiology_orders o on o.id = s.radiology_order_id",
                "o.patient_id = ? and o.organization_id = ? and r.status in ('FINALIZED','AMENDED')"),
        DICOM("r.id, r.study_instance_uid, r.accession_number, r.study_date, r.study_description, r.status",
                "dicom_studies r join radiology_studies s on s.id = r.radiology_study_id join radiology_orders o on o.id = s.radiology_order_id",
                "o.patient_id = ? and o.organization_id = ? and r.patient_id = o.patient_id"),
        DISCHARGES("r.id, r.discharge_number, r.finalized_at, r.status, r.diagnosis_summary, r.treatment_summary, r.instructions, r.follow_up_instructions",
                "discharges r join admissions a on a.id = r.admission_id",
                "a.patient_id = ? and a.organization_id = ? and r.status = 'FINALIZED'"),
        PAYMENTS("r.id, r.amount, r.currency_code, r.status, r.paid_at, r.reference_number",
                "patient_payments r join patient_bills b on b.id = r.patient_bill_id",
                "r.patient_id = ? and b.organization_id = ? and r.patient_id = b.patient_id"),
        RECEIPTS("r.id, r.receipt_number, r.issued_at, r.document_id",
                "patient_receipts r join patient_payments p on p.id = r.patient_payment_id join patient_bills b on b.id = p.patient_bill_id",
                "p.patient_id = ? and b.organization_id = ? and p.patient_id = b.patient_id"),
        NOTIFICATIONS("r.id, r.channel, r.title, r.body, r.status, r.created_at",
                "notifications r", "r.patient_id = ? and r.organization_id = ?");

        final String columns, from, where;
        Resource(String columns, String from, String where) {
            this.columns = columns; this.from = from; this.where = where;
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<Map<String, Object>> list(PortalSession session, Resource resource, int page, int size) {
        var pageable = PageRequests.of(page, size);
        String scope = " from " + resource.from + " where " + resource.where;
        Long total = jdbc.queryForObject("select count(*)" + scope, Long.class,
                session.patientId(), session.organizationId());
        var rows = jdbc.queryForList("select " + resource.columns + scope
                        + " order by r.created_at desc, r.id limit ? offset ?",
                session.patientId(), session.organizationId(), pageable.getPageSize(), pageable.getOffset());
        return PageResponse.from(new PageImpl<>(rows, pageable, total == null ? 0 : total), row -> row);
    }
}
