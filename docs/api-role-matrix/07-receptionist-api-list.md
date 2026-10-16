# 07 - RECEPTIONIST API List

**Role code:** `RECEPTIONIST` — **NOT IMPLEMENTED** (no literal; no seed). Status: **PROPOSED**.

## Proposed permission grant (front-desk)

| Area | Endpoints | Proposed permission |
|------|-----------|---------------------|
| Patients | GET/POST/PUT /api/v1/patients**, contacts, identifiers, consents | (no code — gap); seed PATIENT_IDENTIFIER_* / PATIENT_CONSENT_* |
| Appointments | GET/POST/PUT /api/v1/appointments**, confirm/check-in/complete/no-show/cancel | APPOINTMENT_VIEW / APPOINTMENT_CREATE / APPOINTMENT_UPDATE / APPOINTMENT_CANCEL |
| Appointment types | GET /appointment-types | APPOINTMENT_VIEW |
| OPD | GET/POST /opd-visits**, /opd/queue call/start, check-in | OPD_VIEW / OPD_CREATE / OPD_UPDATE |
| Visit types | GET /visit-types | OPD_VIEW |
| Doctors (read) | GET /doctors, /doctors/{id}/schedules | DOCTOR_VIEW / DOCTOR_SCHEDULE_VIEW |
| Patient billing (create/collect) | GET/POST /patient-bills**, POST /patient-bills/{billId}/payments, GET /patient-receipts** | PATIENT_BILL_VIEW / PATIENT_BILL_CREATE / PATIENT_PAYMENT_CREATE / PATIENT_PAYMENT_VIEW |
| IPD admission (front-desk) | POST /admissions, GET /admissions/{id}, POST bed-assignment | IPD_ADMISSION_CREATE / IPD_BED_ASSIGN |
| Documents | GET/POST /documents** | DOCUMENT_VIEW / DOCUMENT_UPLOAD |

## Status per endpoint

- **ALLOW:** none (not implemented).
- **PROPOSED:** above.
- **DENY (by design):** refund approval/processing, audit, RBAC admin, Saas* billing, master-data writes, organization/company/branch administration, report exports.
- **UNKNOWN:** patient CRUD, patient payments reads — services lack checks.

## Gaps

1. No role literal; no permission code for patient CRUD.
2. Front-desk user management not scoped.
3. Refund `REQUEST` vs `APPROVE` separation is a good model to reuse for receptionist cash collection.
