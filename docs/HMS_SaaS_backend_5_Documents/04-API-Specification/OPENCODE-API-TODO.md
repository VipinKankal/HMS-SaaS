# OpenCode API Implementation Checklist

Owner: **OpenCode** (sole implementation agent). Verifier: **Codex**.

Master register: `API-IMPLEMENTATION-TODO.md`. Codex's own work: `CODEX-API-TODO.md`.

Legend:
- OpenCode Impl: `[ ]` pending | `[x]` completed | `[~]` partial/in-progress
- Codex Verification: `Pending` | `Passed` | `Failed` | `Blocked`

Stable IDs match `API-IMPLEMENTATION-TODO.md`. OpenCode pending counts never include Codex-assigned tasks, and vice versa.

## OpenCode implementation work

| Task ID | Requirement | OpenCode Impl | Codex Verification | Evidence |
| --- | --- | --- | --- | --- |
| GLB-01 | Base URL `/api/v1` | [x] | Pending | All controllers use `/api/v1` |
| GLB-02 | Success envelope | [x] | Pending | `common/response/ApiResponse` |
| GLB-03 | Error envelope | [x] | Pending | `common/response/ApiErrorResponse` |
| GLB-04 | Request ID propagation | [x] | Pending | `common/web/RequestIdFilter` |
| GLB-05 | JWT + refresh security | [x] | Pending | `auth`, `user/RefreshToken*` |
| GLB-06 | Permission authorization coverage | [~] | Pending | Verify all protected ops enforce permissions |
| GLB-07 | Tenant isolation | [~] | Pending | `common/tenant/TenantContext` |
| GLB-08 | Branch isolation | [~] | Pending | Tenant + branch access services |
| GLB-09 | Pagination max 100 | [x] | Pending | `common/pagination/PageRequests` |
| GLB-10 | Standard error codes coverage | [~] | Pending | Audit all services for codes |
| GLB-11 | Audit logging coverage | [~] | Pending | `audit/AuditService` |
| GLB-12 | Controlled state transitions | [~] | Pending | Appointment/OPD/etc states |
| GLB-13 | Idempotency financial/webhook | [~] | Pending | `common/idempotency` |
| GLB-14 | OpenAPI docs coverage | [~] | Pending | SpringDoc annotations |
| GLB-15 | API versioning | [x] | Pending | `/api/v1` only |
| GLB-16 | Idempotency-Key handling | [~] | Pending | `common/idempotency` |
| GLB-17 | Feature enforcement | [x] | Pending | `FeatureEnforcementInterceptor` |
| GLB-18 | BigDecimal money | [~] | Pending | Audit billing services |
| GLB-19 | Rate limiting | [x] | Pending | interceptor+props+config+defaults |
| GLB-20 | Health endpoints | [x] | Pending | `actuator` |
| AUTH-01..04 | auth login/refresh/logout/change-password | [x] | Pending | `auth/AuthController` |
| ME-01..05 | me endpoints + branch select | [x] | Pending | `auth/MeController` |
| COMP-01..04 | company CRUD | [x] | Pending | `company/CompanyController` |
| COMP-05 | `PATCH /companies/{id}/status` | [x] | Pending | service+controller+tests |
| ORG-01..04 | organization CRUD | [x] | Pending | `organization/OrganizationController` |
| ORG-05 | `PATCH /organizations/{id}/status` | [x] | Pending | service+controller+tests |
| BR-01..04 | branch CRUD | [x] | Pending | `branch/BranchController` |
| BR-05 | `PATCH /branches/{id}/status` | [x] | Pending | service+controller+tests |
| DEPT-01..04 | department CRUD | [x] | Pending | `master/DepartmentController` |
| DEPT-05 | `PATCH /departments/{id}/status` | [x] | Pending | service+controller+tests |
| USR-01..06 | user endpoints | [x] | Pending | `user/UserController` |
| ROLE-01..07 | role + permission mgmt | [x] | Pending | `rbac/RoleController` |
| ROLE-08 | `POST /users/{id}/roles` assign | [~] | Pending | Verify assign endpoint exists |
| ROLE-09 | `DELETE /users/{id}/roles/{roleId}` | [x] | Pending | `rbac/UserRoleController` |
| PAT-01..05 | patient search/create/get/update/archive | [~] | Pending | Add email/mobile/identifier filters |
| PAT-06..09 | patient contacts | [~] | Pending | GET/POST class-level mapping |
| PAT-10..11 | patient identifiers | [~] | Pending | GET/POST class-level mapping |
| PAT-12..13 | patient consents | [~] | Pending | GET/POST class-level mapping |
| DOC-01..18 | doctor + schedule + leave + blocked-slot + fees | [x] | Pending | Multiple doctor controllers (Codex mid-edit) |
| APPT-01..04 | appointment CRUD | [x] | Pending | `appointment/AppointmentController` |
| APPT-05..09 | appointment state commands | [x] | Pending | service+controller endpoints |
| APPT-10 | appointment availability | [~] | Pending | service+controller added |
| OPD-01..05 | opd visit lifecycle | [x] | Pending | `opd/OpdVisitController` |
| OPD-06 | `GET /opd/queue` | [x] | Pending | service+controller |
| OPD-07..08 | queue call/start | [x] | Pending | `opd/queue/OpdQueueController` |
| OPD-09..10 | visit vitals | [~] | Pending | requires visit-level vitals API implementation (patient vitals exists) |
| CLIN-01..21 | consultation/note/diagnosis/prescription | [x] | Pending | `clinical/*` |
| IPD-01..22 | admissions/beds/wards/rooms/discharge | [x] | Pending | `ipd/*` |
| LAB-01..24 | lab endpoints at `/lab/*` | [x] | Pending | Aliases added to LabSample/LabResult/LabReport controllers |
| RAD-01..20 | radiology endpoints | [x] | Pending | `radiology/*` |
| DCM-01..05 | dicom endpoints at `/dicom/*` | [x] | Pending | Aliases added to PacsController |
| PBIL-01..19 | patient billing endpoints | [x] | Pending | `patientbilling/*` |
| SBIL-01..17 | subscription/plan/feature | [x] | Pending | `subscription/*` |
| SBIL-18..34 | saas invoice/payment/coupon/refund at `/saas/*` | [x] | Pending | Aliases + refunds/reports added |
| NOTIF-01..02 | notification list/get | [x] | Pending | `notification/NotificationController` |
| NOTIF-03..04 | notification read/read-all | [x] | Pending | POST /notifications/{id}/read, POST /notifications/read-all |
| NOTIF-05..07 | notification templates | [x] | Pending | GET/POST /notification-templates, PUT /notification-templates/{id} |
| DOCM-01..02 | document list/create | [x] | Pending | `DocumentController` GET/POST |
| DOCM-03..05 | document get/download/versions | [x] | Pending | GET /{id}/download, GET /{id}/versions |
| PORT-01..17 | patient portal endpoints | [~] | Pending | Missing refresh/PUT me/dicom-studies |
| AUD-01..02 | audit list/get | [x] | Pending | `audit/AuditController` |
| RPT-01..11 | hospital reports | [x] | Pending | 11 explicit slugs + generic /{code} |
| RPT-12..17 | saas reports | [x] | Pending | 6 endpoints at /api/v1/saas/reports |
| EXP-01..03 | export request/status/download | [~] | Pending | Verify contract |
| HLTH-01..02 | health endpoints | [~] | Pending | Verify protected detail |
| WHK-01 | patient payment webhook | [x] | Pending | `PatientPaymentWebhookController` |
| WHK-02 | saas payment webhook | [x] | Pending | `SaasPaymentWebhookController` |
| WHK-03 | pacs webhook | [x] | Pending | `PacsWebhookController` |

## OpenCode work log

- 2026-10-13: Read API + Backend specifications. Inventoried 82 controllers/modules. Built master register and agent checklists. Identified highest-priority missing/short-contract items: status PATCH endpoints (company/organization/branch/department), appointment state commands + availability, OPD queue listing + visit vitals, lab/dicom/saas path aliases, notifications read/templates, saas refunds/reports, webhooks.
- 2026-10-13: Implemented COMP-05, ORG-05, BR-05, DEPT-05 (`PATCH /{module}/{id}/status`) with status normalization (ACTIVE/INACTIVE), audit recording, controller mappings, and unit tests (8 new tests). Verified compile + tests green in an isolated git worktree because Codex's uncommitted edits currently break the main tree (see Blockers).
- 2026-10-13: Implemented LAB-01..24, DCM-01..05, SBIL-18..34, NOTIF-03..07, DOCM-01..05, RPT-01..17, WHK-02, WHK-03:
  - **LAB**: Added `/lab/*` path aliases to LabSampleController, LabResultController, LabReportController (11 new explicit endpoints alongside existing).
  - **DCM**: Added `/dicom/*` aliases to PacsController; optional radiologyStudyId on GET /studies; new GET /series/{seriesId}/instances.
  - **SBIL**: Added `/saas/*` aliases to SaasInvoiceController, SaasPaymentController, SaasCouponController; implemented SaasRefund stack (repository/service/controller); implemented SaasReport stack (6 endpoints at /api/v1/saas/reports).
  - **NOTIF**: Migration V22 (read_at); NotificationEntity+Response+Mapper readAt; NotificationRepository.markAllRead; NotificationTemplateRepository.search; NotificationService markRead/markAllRead/listTemplates/createTemplate/updateTemplate; Controller POST /notifications/{id}/read, POST /notifications/read-all, GET/POST /notification-templates, PUT /notification-templates/{templateId}.
  - **DOCM**: DocumentService.listVersions, DocumentMapper.toVersionResponse; Controller GET /{documentId}/download (alias), GET /{documentId}/versions.
  - **RPT**: 11 new tenant-scoped providers (OPD, Appointments, Patients, IPD, Occupancy, Laboratory, Radiology, Patient Billing, Payments, Outstanding, Refunds); added searchByOrgAndBranch queries to Admission/Bed/Ward/Room repositories; registered all 13 codes in ReportRegistry; added explicit GET /api/v1/reports/{opd,appointments,patients,ipd,occupancy,laboratory,radiology,patient-billing,payments,outstanding,refunds} mappings.
  - **WHK**: SaasPaymentWebhookController at /api/v1/webhooks/payments/saas (HMAC verify + idempotent completeFromGateway); PacsWebhookController at /api/v1/webhooks/pacs (HMAC verify + syncStudy/syncSeries).
  - All changes compile clean; mock suite 695/0/2/58; isolated PG suite 11/0/0 (DatabaseFoundation 4 + NotificationIntegration 7).
