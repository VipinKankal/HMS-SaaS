# 06 - DOCTOR API List

**Role code:** `DOCTOR` — **NOT IMPLEMENTED as a role literal.** Only `DOCTOR_*` *permissions* exist (seeded in V26). Status: **PROPOSED**.

## Proposed permission grant (clinical-facing)

| Area | Endpoints | Proposed permission |
|------|-----------|---------------------|
| Own profile/schedule read | GET /api/v1/doctors/{id}, /doctors/{doctorId}/schedules, /fees, /leaves, /blocked-slots | DOCTOR_VIEW / DOCTOR_PROFILE_VIEW / DOCTOR_SCHEDULE_VIEW |
| Appointment read | GET /api/v1/appointments, /appointments/{id} | APPOINTMENT_VIEW |
| OPD read/work | GET /api/v1/opd-visits**, /opd/queue | OPD_VIEW |
| Consultations | GET/POST /api/v1/opd-visits/{visitId}/consultations, PUT /consultations/{id}, POST .../complete, .../amend | CONSULTATION_CREATE / CONSULTATION_COMPLETE / CONSULTATION_AMEND |
| Clinical notes | /api/v1/consultations/{id}/notes, /clinical-notes/{id}/finalize, /amend | OPD_VIEW / CONSULTATION_CREATE / CONSULTATION_COMPLETE / CONSULTATION_AMEND |
| Diagnosis | /api/v1/opd-visits/{visitId}/diagnoses | (UNKNOWN; seed CLINICAL_DIAGNOSIS_VIEW) |
| Prescriptions | /api/v1/opd-visits/{visitId}/prescriptions, /prescriptions/{id}** | (UNKNOWN; seed CLINICAL_PRESCRIPTION_VIEW) |
| Lab orders | POST /api/v1/lab-orders**, GET /lab-results** | (UNKNOWN; seed LAB_ORDER_CREATE / LAB_RESULT_VIEW) |
| Radiology orders | POST /api/v1/radiology/orders | RADIOLOGY_ORDER_CREATE |
| Lab/Radiology reports read | GET /lab-reports**, /radiology/studies/{id}/report | LAB_RESULT_VIEW / RADIOLOGY_REPORT_VIEW |
| IPD rounds | GET /api/v1/admissions**, POST /admissions/{id}/doctors | IPD_ADMISSION_VIEW (seed) |
| Patient read | GET /api/v1/patients/{id}, /patients/{id}/vitals | (no code — gap; seed PATIENT_VITAL_VIEW) |
| Documents | GET/POST /documents** | DOCUMENT_VIEW / DOCUMENT_UPLOAD / DOCUMENT_DOWNLOAD |

## Status per endpoint

- **ALLOW:** none (role not implemented).
- **PROPOSED:** above, contingent on permission grants.
- **DENY (by design):** RBAC administration, company/org/branch admin, Saas* billing, audit, master-data writes, payment/refund processing.
- **UNKNOWN:** most clinical services expose only authentication today; a DOCTOR (or any authenticated user) can currently call many of these without a permission check.

## Gaps

1. No `requireRole("DOCTOR")`; must be expressed via permissions.
2. Clinical services (`ClinicalNoteService` excepted) rely on `ClinicalAccessService` wrappers whose permission values weren't resolvable from the sweep → verify before enforcing.
3. No permission code guards patient CRUD or consultations read.
