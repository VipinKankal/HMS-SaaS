-- V40: Restore receptionist permission seeds that were incorrectly added to
-- already-applied V26 and V32 migrations.  This migration is deliberately
-- forward-only so deployed Flyway history remains immutable.
INSERT INTO permissions (id, code, name, module, action, status, created_at)
SELECT gen_random_uuid(), v.code, v.name, v.module, v.action, 'ACTIVE', NOW()
FROM (VALUES
    ('RECEP_DASHBOARD_VIEW', 'View Receptionist Dashboard', 'RECEPTIONIST', 'VIEW'),
    ('RECEP_PATIENT_REGISTER', 'Register Patient', 'RECEPTIONIST', 'CREATE'),
    ('RECEP_APPOINTMENT_VIEW', 'View Receptionist Appointment', 'RECEPTIONIST', 'VIEW'),
    ('RECEP_APPOINTMENT_CREATE', 'Create Receptionist Appointment', 'RECEPTIONIST', 'CREATE'),
    ('RECEP_APPOINTMENT_UPDATE', 'Update Receptionist Appointment', 'RECEPTIONIST', 'UPDATE'),
    ('RECEP_APPOINTMENT_CANCEL', 'Cancel Receptionist Appointment', 'RECEPTIONIST', 'CANCEL'),
    ('RECEP_APPOINTMENT_CHECK_IN', 'Check In Receptionist Appointment', 'RECEPTIONIST', 'CHECK_IN'),
    ('RECEP_PATIENT_VIEW', 'View Receptionist Patient', 'RECEPTIONIST', 'VIEW'),
    ('RECEP_BED_VIEW', 'View Receptionist Bed', 'RECEPTIONIST', 'VIEW'),
    ('RECEP_PATIENT_CREATE', 'Create Receptionist Patient', 'RECEPTIONIST', 'CREATE'),
    ('RECEP_PATIENT_UPDATE', 'Update Receptionist Patient', 'RECEPTIONIST', 'UPDATE'),
    ('RECEP_ADMISSION_VIEW', 'View Receptionist Admission', 'RECEPTIONIST', 'VIEW'),
    ('RECEP_ADMISSION_CREATE', 'Create Receptionist Admission', 'RECEPTIONIST', 'CREATE'),
    ('RECEP_DISCHARGE_VIEW', 'View Receptionist Discharge', 'RECEPTIONIST', 'VIEW'),
    ('RECEP_BILL_VIEW', 'View Receptionist Bill', 'RECEPTIONIST', 'VIEW'),
    ('RECEP_PAYMENT_VIEW', 'View Receptionist Payment', 'RECEPTIONIST', 'VIEW'),
    ('RECEP_PAYMENT_CREATE', 'Create Receptionist Payment', 'RECEPTIONIST', 'CREATE'),
    ('RECEP_REFUND_REQUEST', 'Request Receptionist Refund', 'RECEPTIONIST', 'REQUEST'),
    ('RECEP_DOCUMENT_VIEW', 'View Receptionist Document', 'RECEPTIONIST', 'VIEW'),
    ('RECEP_QUEUE_VIEW', 'View Receptionist Queue', 'RECEPTIONIST', 'VIEW'),
    ('RECEP_TASK_VIEW', 'View Receptionist Task', 'RECEPTIONIST', 'VIEW'),
    ('RECEP_WORKLIST_VIEW', 'View Receptionist Worklist', 'RECEPTIONIST', 'VIEW'),
    ('RECEP_HANDOVER_VIEW', 'View Receptionist Handover', 'RECEPTIONIST', 'VIEW')
) AS v(code, name, module, action)
ON CONFLICT (code) DO NOTHING;
