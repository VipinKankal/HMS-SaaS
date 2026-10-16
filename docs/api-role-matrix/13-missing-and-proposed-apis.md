# 13 - Missing & Proposed APIs

This file lists (a) **missing** endpoints expected by the 10-role operating model but not present in the backend, and (b) **proposed** endpoints to close RBAC/operational gaps. Nothing here changes the codebase.

## A. Missing for SUPER_ADMIN / COMPANY_ADMIN

| Proposed endpoint | Why needed |
|-------------------|-----------|
| `POST /api/v1/companies/{id}/suspend` / `resume` | Only `PATCH .../status` exists; explicit suspend/resume lifecycle is expected |
| `GET /api/v1/companies/{id}/usage` | Tenant usage/billing visibility |
| `GET /api/v1/subscriptions/{id}/invoices` | Link subscription→SaaS invoices |
| `POST /api/v1/subscriptions/{id}/change-plan` | Plan change not exposed (only activate/cancel/pause/resume/status) |
| `GET /api/v1/permissions?module=` filtering | Catalog browsing for admins |
| `POST /api/v1/roles/{id}/clone` | Common admin convenience; absent |

## B. Missing for ORGANIZATION_ADMIN / BRANCH_ADMIN

| Proposed endpoint | Why needed |
|-------------------|-----------|
| `GET /api/v1/organizations/{id}/branches` | No org→branch listing; branch list not org-scoped |
| `GET /api/v1/branches/{id}/users` | Branch-scoped user listing absent |
| `GET /api/v1/branches/{id}/summary` | Branch dashboard/rollup absent |
| Tenant-scope enforcement hooks | `requireOrganizationMatch` / `requireBranchId` exist but unused |

## C. Missing for DOCTOR

| Proposed endpoint | Why needed |
|-------------------|-----------|
| `GET /api/v1/doctors/me` / `/doctors/{id}/me` | No "my profile" convenience |
| `GET /api/v1/doctors/me/appointments` | Doctor's own schedule view |
| `POST /api/v1/doctors/{id}/availability` | Availability beyond weekly schedule/blocked-slots |
| `GET /api/v1/clinical/patients/{patientId}/history` | Consolidated patient clinical timeline |
| `GET /api/v1/prescriptions?providerId=` | Prescription history filter by provider |
| Consultation read endpoint contract | `GET /consultations/{id}` exists but permission is UNKNOWN |

## D. Missing for RECEPTIONIST

| Proposed endpoint | Why needed |
|-------------------|-----------|
| `GET /api/v1/appointments?date=&doctorId=&branchId=` | Front-desk day view (filtering unconfirmed) |
| `POST /api/v1/appointments/{id}/reschedule` | Only status/confirm/check-in/complete/cancel exist |
| `GET /api/v1/patients/{id}/outstanding` | Balance lookup at desk |
| `POST /api/v1/patients/quick-register` | Fast registration flow absent |

## E. Missing for LAB_TECHNICIAN

| Proposed endpoint | Why needed |
|-------------------|-----------|
| Explicit `POST /api/v1/lab-results/{id}/verify` | Verify path exists in service but no clear HTTP mapping |
| Explicit `POST /api/v1/lab-results/{id}/finalize` | Same |
| `GET /api/v1/lab-worklists?status=&branchId=` | Worklist/queue absent |
| `POST /api/v1/lab-reports/{id}/release` | Report delivery to ordering doctor/portal |

## F. Missing for RADIOLOGIST

| Proposed endpoint | Why needed |
|-------------------|-----------|
| `GET /api/v1/radiology/worklists?status=` | Modality/reading worklist absent |
| `POST /api/v1/radiology/studies/{id}/assign` | Assign to radiologist absent |
| `POST /api/v1/radiology/reports/{id}/release` | Report release/portal publish absent |
| `GET /api/v1/pacs/studies/{id}/preview` | Thumbnail/preview absent (only full viewer) |

## G. Missing for ACCOUNTANT

| Proposed endpoint | Why needed |
|-------------------|-----------|
| `GET /api/v1/patient-bills?status=&patientId=` | Bill search filters (unconfirmed) |
| `POST /api/v1/patient-bills/{id}/write-off` | Bad-debt/write-off absent |
| `GET /api/v1/patient-payments?date=` | Cashier day-close report |
| `POST /api/v1/patient-receipts/{id}/reprint` | Receipt reprint |
| `GET /api/v1/patient-refunds?status=` | Refund queue filter |
| Refund segregation-of-duties enforcement | Ensure APPROVE/PROCESS not granted with REQUEST |

## H. Missing for PATIENT (portal)

| Proposed endpoint | Why needed |
|-------------------|-----------|
| `POST /api/v1/portal/appointments` | Self-booking |
| `POST /api/v1/portal/appointments/{id}/cancel` | Self-cancel |
| `PUT /api/v1/portal/me/contacts` | Update contact info |
| `POST /api/v1/portal/payments` | Pay a bill online |
| `GET /api/v1/portal/reports/{id}/pdf` | Report download |
| `POST /api/v1/portal/auth/forgot-password` | Portal password recovery (only staff flow exists) |

## I. Cross-cutting missing capabilities

| Capability | Status |
|-----------|--------|
| Wildcard/super permission (`*`) | Absent — SUPER_ADMIN still needs explicit grants |
| Permission catalog auto-sync with code | Absent — caused drift (§6 of 00) |
| `@PreAuthorize` declarative guards | Absent — imperative only |
| Object-level authorization helper usage | `requireOrganizationMatch` unused |
| Patient-ownership assertion in services | Not verified / largely absent |
| Rate-limit per-endpoint policy | Global only |
| Bulk/report export RBAC on all report types | Partial (`ReportPermissions` only) |

## J. Reconciliation items (not new APIs, but required)

1. Align seed with code: add `OPD_CREATE/UPDATE`, `VISIT_TYPE_MANAGE`, `APPOINTMENT_TYPE_MANAGE`, `CONSULTATION_CREATE/COMPLETE/AMEND`, `PATIENT_BILL_*`, `PATIENT_PAYMENT_*`, `PATIENT_REFUND_*`, `DOCUMENT_VIEW/DELETE`, `LAB_RESULT_ENTER/VERIFY/FINALIZE/AMEND`, `RADIOLOGY_REPORT_FINALIZE/AMEND`, `REPORT_VIEW/DOWNLOAD`, `AUDIT_VIEW`, `BREAK_GLASS_REQUEST`; or rename code to match seed (`IPD_BED_ASSIGN`↔`IPD_BED_ALLOCATE`, `ROLE_REMOVE`↔`ROLE_DELETE`, `AUDIT_READ`↔`AUDIT_VIEW`, `BREAK_GLASS_GRANT`↔`BREAK_GLASS_REQUEST`, `REPORT_QUERY`↔`REPORT_VIEW`).
2. Seed role codes and default `role_permissions` for the 10 roles.
3. Add permission codes for patient CRUD, receipts, payment/refund methods, notifications send, organizations/branches/companies CRUD, subscriptions/plans/features.
