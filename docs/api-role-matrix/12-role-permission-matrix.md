# 12 - Role × Permission Matrix

**Important caveats**
- Roles are **data-driven**; only `SUPER_ADMIN` and `COMPANY_ADMIN` are hardcoded. No `role_permissions` seed exists, so the *runtime* grant set per role is **UNKNOWN**.
- Permissions are checked via `requirePermission(code)`; a role must have the permission in the token.
- **Seed-vs-code drift** means several codes are required by code but not seeded (marked ⚠).
- Cell values: **ALLOW** = enforced/expected grant; **PROPOSED** = recommended, not implemented; **DENY** = intentionally blocked; **UNKNOWN** = data not available.

## Role legend
SA=SUPER_ADMIN, CA=COMPANY_ADMIN, OA=ORGANIZATION_ADMIN, BA=BRANCH_ADMIN, DR=DOCTOR, RE=RECEPTIONIST, LT=LAB_TECHNICIAN, RD=RADIOLOGIST, AC=ACCOUNTANT, PT=PATIENT.

## Permission matrix

| Permission (code) | Type | SA | CA | OA | BA | DR | RE | LT | RD | AC | PT | Enforced at |
|-------------------|------|----|----|----|----|----|----|----|----|----|----|-------------|
| ROLE_VIEW | perm | PROPOSED | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | DENY | DENY | DENY | RoleController, PermissionController |
| ROLE_CREATE | perm | ALLOW(role)/PROPOSED | PROPOSED(org-scope) | PROPOSED | DENY | DENY | DENY | DENY | DENY | DENY | DENY | RoleService |
| ROLE_UPDATE | perm | ALLOW(role)/PROPOSED | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | DENY | DENY | DENY | RoleService |
| ROLE_REMOVE ⚠(seed: ROLE_DELETE) | perm | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | DENY | DENY | DENY | DENY | RoleService, UserRoleService |
| ROLE_ASSIGN | perm | ALLOW(role)/PROPOSED | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | DENY | DENY | DENY | RoleService, UserRoleService |
| PERMISSION_VIEW | perm | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | DENY | DENY | DENY | DENY | (seeded; unused) |
| PERMISSION_ASSIGN | perm | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | DENY | DENY | DENY | DENY | (seeded; unused) |
| ORGANIZATION_VIEW | perm | PROPOSED | PROPOSED | ALLOW(own) | PROPOSED | DENY | DENY | DENY | DENY | DENY | DENY | HolidayService |
| ORGANIZATION_UPDATE | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | DENY | DENY | HolidayService |
| ORGANIZATION_CREATE | perm | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | DENY | DENY | DENY | DENY | (seeded; unused) |
| BRANCH_VIEW | perm | PROPOSED | PROPOSED | PROPOSED | ALLOW | DENY | DENY | DENY | DENY | DENY | DENY | (seeded; unused) |
| BRANCH_CREATE | perm | PROPOSED | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | DENY | DENY | DENY | (seeded; unused) |
| BRANCH_UPDATE | perm | PROPOSED | PROPOSED | PROPOSED | ALLOW | DENY | DENY | DENY | DENY | DENY | DENY | (seeded; unused) |
| USER_CREATE | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | DENY | DENY | (seeded; unused) |
| USER_UPDATE | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | DENY | DENY | (seeded; unused) |
| USER_DISABLE | perm | PROPOSED | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | DENY | DENY | DENY | (seeded; unused) |
| USER_UNLOCK | perm | PROPOSED | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | DENY | DENY | DENY | (seeded; unused) |
| PATIENT_* (CRUD) | — | UNKNOWN | UNKNOWN | — | — | — | — | — | — | — | — | **no permission code exists** |
| PATIENT_IDENTIFIER_VIEW/CREATE/UPDATE | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | PROPOSED | PROPOSED | DENY | DENY | PROPOSED | DENY | (seeded; unused) |
| PATIENT_CONSENT_* | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | (seeded; unused) |
| PATIENT_VITAL_VIEW/CREATE/UPDATE | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | (seeded; unused) |
| APPOINTMENT_VIEW | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | DENY | DENY | PROPOSED | DENY | Appointment(Service/Type) |
| APPOINTMENT_CREATE | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | DENY | DENY | DENY | DENY | AppointmentService |
| APPOINTMENT_UPDATE | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | DENY | DENY | DENY | DENY | AppointmentService |
| APPOINTMENT_CANCEL | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | DENY | DENY | DENY | DENY | AppointmentService |
| APPOINTMENT_CHECK_IN | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | DENY | ALLOW | DENY | DENY | DENY | DENY | (seeded; unused) |
| APPOINTMENT_COMPLETE | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | ALLOW | DENY | DENY | DENY | DENY | (seeded; unused) |
| APPOINTMENT_TYPE_MANAGE ⚠ | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | DENY | DENY | AppointmentTypeService |
| OPD_VIEW | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | ALLOW | PROPOSED | DENY | DENY | DENY | OpdVisitService, OpdQueueService, VisitTypeService, ClinicalNoteService |
| OPD_CREATE ⚠ | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | DENY | DENY | DENY | DENY | OpdVisitService |
| OPD_UPDATE ⚠ | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | ALLOW | DENY | DENY | DENY | DENY | OpdVisitService |
| VISIT_TYPE_MANAGE ⚠ | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | DENY | DENY | VisitTypeService |
| CONSULTATION_CREATE ⚠ | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | DENY | DENY | DENY | DENY | DENY | ClinicalNoteService |
| CONSULTATION_COMPLETE ⚠ | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | DENY | DENY | DENY | DENY | DENY | ClinicalNoteService, OpdVisitService |
| CONSULTATION_AMEND ⚠ | perm | PROPOSED | PROPOSED | PROPOSED | DENY | ALLOW | DENY | DENY | DENY | DENY | DENY | ClinicalNoteService |
| CLINICAL_CONSULTATION_VIEW | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | DENY | DENY | DENY | DENY | DENY | (seeded; unused; `ClinicalAccessService` wrapper) |
| CLINICAL_DIAGNOSIS_VIEW | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | DENY | DENY | DENY | DENY | DENY | (seeded; unused) |
| CLINICAL_PRESCRIPTION_VIEW | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | PROPOSED | DENY | DENY | DENY | DENY | (seeded; unused) |
| CLINICAL_NOTE_VIEW | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | DENY | DENY | DENY | DENY | DENY | (seeded; unused) |
| DOCTOR_VIEW | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | ALLOW | DENY | DENY | DENY | DENY | (seeded; unused) |
| DOCTOR_PROFILE_VIEW | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | ALLOW | DENY | DENY | DENY | DENY | (seeded; unused) |
| DOCTOR_SCHEDULE_VIEW | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | ALLOW | DENY | DENY | DENY | DENY | (seeded; unused) |
| DOCTOR_SCHEDULE_CREATE/UPDATE | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | DENY | DENY | DENY | DENY | DENY | (seeded; unused) |
| IPD_ADMISSION_VIEW | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | PROPOSED | DENY | DENY | PROPOSED | DENY | (seeded; unused) |
| IPD_ADMISSION_CREATE | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | DENY | DENY | DENY | DENY | AdmissionService |
| IPD_ADMISSION_UPDATE | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | DENY | DENY | DENY | DENY | AdmissionService |
| IPD_BED_ASSIGN ⚠(seed: IPD_BED_ALLOCATE) | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | DENY | DENY | DENY | DENY | BedAssignmentService |
| IPD_BED_TRANSFER | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | ALLOW | DENY | DENY | DENY | DENY | BedAssignmentService |
| IPD_BED_RELEASE | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | PROPOSED | DENY | DENY | DENY | DENY | BedAssignmentService |
| IPD_DISCHARGE | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | DENY | DENY | DENY | DENY | DENY | (seeded; unused) |
| LAB_ORDER_VIEW | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | PROPOSED | ALLOW | DENY | DENY | DENY | (seeded; unused) |
| LAB_ORDER_CREATE | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | DENY | PROPOSED | DENY | DENY | DENY | (seeded; unused) |
| LAB_RESULT_VIEW | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | PROPOSED | ALLOW | DENY | DENY | DENY | LabResultService |
| LAB_RESULT_ENTER ⚠ | perm | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | ALLOW | DENY | DENY | DENY | LabResultService |
| LAB_RESULT_VERIFY ⚠ | perm | PROPOSED | PROPOSED | DENY | DENY | PROPOSED | DENY | ALLOW | DENY | DENY | DENY | LabResultService |
| LAB_RESULT_FINALIZE ⚠ | perm | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | PROPOSED | DENY | DENY | DENY | LabResultService |
| LAB_RESULT_AMEND ⚠ | perm | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | PROPOSED | DENY | DENY | DENY | LabResultService |
| RADIOLOGY_ORDER_VIEW | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | PROPOSED | PROPOSED | ALLOW | DENY | DENY | (seeded; unused) |
| RADIOLOGY_ORDER_CREATE | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | DENY | PROPOSED | ALLOW | DENY | DENY | RadiologyOrderService |
| RADIOLOGY_REPORT_VIEW | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | PROPOSED | DENY | ALLOW | DENY | DENY | (seeded; unused) |
| RADIOLOGY_REPORT_FINALIZE ⚠ | perm | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | DENY | ALLOW | DENY | DENY | RadiologyReportService |
| RADIOLOGY_REPORT_AMEND ⚠ | perm | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | DENY | ALLOW | DENY | DENY | RadiologyReportService |
| PACS_VIEW | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | DENY | PROPOSED | ALLOW | DENY | DENY | PacsService |
| PACS_STUDY_CREATE | perm | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | PROPOSED | ALLOW | DENY | DENY | PacsService |
| PACS_STUDY_SYNC | perm | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | PROPOSED | ALLOW | DENY | DENY | PacsService |
| PACS_HEALTH_VIEW | perm | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | PROPOSED | ALLOW | DENY | DENY | PacsService |
| PATIENT_BILL_VIEW ⚠ | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | DENY | DENY | ALLOW | DENY | PatientBillService |
| PATIENT_BILL_CREATE ⚠ | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | DENY | ALLOW | DENY | DENY | ALLOW | DENY | PatientBillService |
| PATIENT_CHARGE_CREATE | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | DENY | ALLOW | DENY | DENY | ALLOW | DENY | PatientChargeService |
| PATIENT_CHARGE_UPDATE/DELETE | perm | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | DENY | DENY | PROPOSED | DENY | (seeded; unused) |
| PATIENT_PAYMENT_VIEW ⚠ | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | DENY | ALLOW | DENY | DENY | ALLOW | DENY | PatientPaymentService |
| PATIENT_PAYMENT_CREATE ⚠ | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | DENY | ALLOW | DENY | DENY | ALLOW | DENY | PatientPaymentService |
| PATIENT_REFUND_VIEW ⚠ | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | ALLOW | DENY | PatientRefundService |
| PATIENT_REFUND_REQUEST ⚠ | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | DENY | ALLOW | DENY | DENY | ALLOW | DENY | PatientRefundService |
| PATIENT_REFUND_APPROVE ⚠ | perm | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | DENY | DENY | PROPOSED | DENY | PatientRefundService |
| PATIENT_REFUND_PROCESS ⚠ | perm | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | DENY | DENY | PROPOSED | DENY | PatientRefundService |
| DOCUMENT_VIEW ⚠ | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW | DENY | DocumentService |
| DOCUMENT_UPLOAD | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW | DENY | DocumentService |
| DOCUMENT_DELETE ⚠ | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | PROPOSED | PROPOSED | PROPOSED | PROPOSED | PROPOSED | DENY | DocumentService |
| DOCUMENT_DOWNLOAD | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW | DENY | DocumentService |
| REPORT_QUERY (seed) | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | PROPOSED | PROPOSED | DENY | DENY | PROPOSED | DENY | (seeded; unused) |
| REPORT_VIEW ⚠ | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | PROPOSED | PROPOSED | PROPOSED | PROPOSED | ALLOW | DENY | ReportQueryService, ReportExportService |
| REPORT_EXPORT | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | ALLOW | DENY | ReportExportService |
| REPORT_DOWNLOAD ⚠ | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | ALLOW | DENY | ReportExportService |
| AUDIT_READ (seed) | perm | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | DENY | DENY | DENY | DENY | (seeded; unused) |
| AUDIT_VIEW ⚠ | perm | PROPOSED | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | DENY | DENY | DENY | AuditQueryService |
| BREAK_GLASS_GRANT (seed) | perm | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | DENY | DENY | DENY | DENY | (seeded; unused) |
| BREAK_GLASS_REQUEST ⚠ | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | DENY | BreakGlassService |
| NOTIFICATION_VIEW | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | PROPOSED | PROPOSED | PROPOSED | PROPOSED | PROPOSED | AUTH-ONLY(self) | (seeded; unused) |
| NOTIFICATION_SEND | perm | PROPOSED | PROPOSED | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | DENY | DENY | (seeded; unused) |
| SAAS_INVOICE_CREATE/UPDATE/CANCEL | perm | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | DENY | DENY | DENY | DENY | (seeded; unused; Saas uses roles) |
| SUBSCRIPTION_VIEW/CANCEL/RENEW | perm | PROPOSED | PROPOSED | DENY | DENY | DENY | DENY | DENY | DENY | DENY | DENY | (seeded; unused) |

## Role-guard matrix (non-permission)

| Guard | SA | CA | OA | BA | DR | RE | LT | RD | AC | PT |
|-------|----|----|----|----|----|----|----|----|----|----|
| `requireRole("SUPER_ADMIN")` (master data, system roles) | ALLOW | DENY | DENY | DENY | DENY | DENY | DENY | DENY | DENY | DENY |
| `requireAnyRole("SUPER_ADMIN","COMPANY_ADMIN")` (Saas* billing) | ALLOW | ALLOW | DENY | DENY | DENY | DENY | DENY | DENY | DENY | DENY |

## Summary of matrix gaps

1. **30+ permission codes needed by code are not seeded** (⚠) → those actions fail closed (403) on a fresh DB, which is *safe but non-functional*.
2. **~15 seeded codes are never enforced** → dead entries that mislead admins into thinking access is controlled.
3. **Multiple sensitive areas have no permission code at all**: patients, contacts, receipts, payment/refund methods, notifications send, companies, organizations CRUD, branches CRUD, subscriptions, plans, features, radiology study workflow, lab orders/samples/reports, master-data reads.
4. **No role literal** for OA/BA/DR/RE/LT/RD/AC → must be permission-only (or codes must be added).
5. **PATIENT** is out of band (portal session), not part of the RBAC matrix.
