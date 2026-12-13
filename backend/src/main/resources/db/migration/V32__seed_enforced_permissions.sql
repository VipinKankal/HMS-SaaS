-- V32: Seed permissions enforced by code but missing from previous catalog versions.
-- ON CONFLICT (code) DO NOTHING ensures idempotency.

INSERT INTO permissions (id, code, name, module, action, status, created_at)
SELECT gen_random_uuid(), v.code, v.name, v.module, v.action, v.status, NOW()
FROM (VALUES
    ('OPD_CREATE', 'Create OPD Visit', 'OPD', 'CREATE', 'ACTIVE'),
    ('OPD_UPDATE', 'Update OPD Visit', 'OPD', 'UPDATE', 'ACTIVE'),
    ('CONSULTATION_CREATE', 'Create Consultation', 'CLINICAL', 'CREATE', 'ACTIVE'),
    ('CONSULTATION_COMPLETE', 'Complete Consultation', 'CLINICAL', 'COMPLETE', 'ACTIVE'),
    ('CONSULTATION_AMEND', 'Amend Consultation', 'CLINICAL', 'AMEND', 'ACTIVE'),
    ('IPD_BED_ASSIGN', 'Assign IPD Bed', 'IPD', 'ASSIGN', 'ACTIVE'),
    ('VISIT_TYPE_MANAGE', 'Manage Visit Type', 'OPD', 'MANAGE', 'ACTIVE'),
    ('APPOINTMENT_TYPE_MANAGE', 'Manage Appointment Type', 'APPOINTMENT', 'MANAGE', 'ACTIVE'),
    ('PATIENT_REFUND_VIEW', 'View Patient Refund', 'PATIENT_BILLING', 'VIEW', 'ACTIVE'),
    ('LAB_RESULT_ENTER', 'Enter Lab Result', 'LABORATORY', 'ENTER', 'ACTIVE'),
    ('LAB_RESULT_VERIFY', 'Verify Lab Result', 'LABORATORY', 'VERIFY', 'ACTIVE'),
    ('LAB_RESULT_FINALIZE', 'Finalize Lab Result', 'LABORATORY', 'FINALIZE', 'ACTIVE'),
    ('LAB_RESULT_AMEND', 'Amend Lab Result', 'LABORATORY', 'AMEND', 'ACTIVE'),
    ('DOCUMENT_VIEW', 'View Document', 'DOCUMENT', 'VIEW', 'ACTIVE'),
    ('DOCUMENT_DELETE', 'Delete Document', 'DOCUMENT', 'DELETE', 'ACTIVE'),
    ('PATIENT_BILL_VIEW', 'View Patient Bill', 'PATIENT_BILLING', 'VIEW', 'ACTIVE'),
    ('PATIENT_BILL_CREATE', 'Create Patient Bill', 'PATIENT_BILLING', 'CREATE', 'ACTIVE'),
    ('PATIENT_PAYMENT_VIEW', 'View Patient Payment', 'PATIENT_BILLING', 'VIEW', 'ACTIVE'),
    ('PATIENT_PAYMENT_CREATE', 'Create Patient Payment', 'PATIENT_BILLING', 'CREATE', 'ACTIVE'),
    ('PATIENT_REFUND_REQUEST', 'Request Patient Refund', 'PATIENT_BILLING', 'REQUEST', 'ACTIVE'),
    ('PATIENT_REFUND_APPROVE', 'Approve Patient Refund', 'PATIENT_BILLING', 'APPROVE', 'ACTIVE'),
    ('PATIENT_REFUND_PROCESS', 'Process Patient Refund', 'PATIENT_BILLING', 'PROCESS', 'ACTIVE'),
    ('PATIENT_REFUND_EXECUTE', 'Execute Patient Refund', 'PATIENT_BILLING', 'EXECUTE', 'ACTIVE'),
    ('RADIOLOGY_REPORT_FINALIZE', 'Finalize Radiology Report', 'RADIOLOGY', 'FINALIZE', 'ACTIVE'),
    ('RADIOLOGY_REPORT_AMEND', 'Amend Radiology Report', 'RADIOLOGY', 'AMEND', 'ACTIVE'),
    ('BREAK_GLASS_REQUEST', 'Request Break Glass Access', 'BREAK_GLASS', 'REQUEST', 'ACTIVE')
) AS v(code, name, module, action, status)
ON CONFLICT (code) DO NOTHING;
