# HMS SaaS API documentation

Spring Boot 4 / Spring MVC modular monolith, Java 25 (LTS), PostgreSQL, Flyway, Spring Security and springdoc 3. DTO schemas and validation constraints are read from actual controller signatures and Jakarta validation annotations.

## Run locally

Configure the development database and signing keys as described in the project README, then run `mvn spring-boot:run`. The default API origin is `http://localhost:8080`; API paths already include `/api/v1`.

- Swagger UI: http://localhost:8080/api-docs (redirects to the packaged Swagger UI).
- OpenAPI 3.0 JSON: http://localhost:8080/v3/api-docs
- OpenAPI YAML: http://localhost:8080/v3/api-docs.yaml
- Export: `curl.exe http://localhost:8080/v3/api-docs -o docs/openapi.json` and `curl.exe http://localhost:8080/v3/api-docs.yaml -o docs/openapi.yaml`.
- Override the origin with `HMS_OPENAPI_SERVER_URL` (Spring relaxed binding for `hms.openapi.server-url`); default `/` uses the current origin. Include any deployment context path in an explicit origin. Set `HMS_OPENAPI_VERSION` to override the displayed version.
- Development enables docs. Production disables both endpoints and UI unless `HMS_OPENAPI_ENABLED=true`. Restrict documentation access at your ingress when enabling it in production. Authorization is not persisted in browser storage.

## Authentication and testing

1. Call the public staff login operation with a real test account. Copy `data.accessToken` into **Authorize → staffJwt** without the Bearer prefix. Login may require an organization and MFA code; use the generated schema.
2. For patient portal APIs, log in through `/api/v1/portal/auth/login` and put `data.token` into **portalSession**. These opaque tokens cannot be used for staff APIs. Portal logout is idempotent and accepts a missing token.
3. Webhooks require `X-Webhook-Timestamp` plus `X-Webhook-Signature`: hexadecimal HMAC-SHA256 of UTF-8 `timestamp + '.'` followed by the exact body bytes, with the configured secret. A signature is valid for a 300-second window; changing JSON whitespace invalidates it. Never paste the secret into Swagger.
4. Expand a module and use **Try it out**. Query defaults, path types, JSON schemas and response envelopes come from the controller and DTO definitions. Page numbering starts at zero. Only supply filters/sorting supported by that operation.
5. Document upload endpoints accept JSON `contentBase64`; the project has no multipart/file-upload controller. Binary content/download endpoints use the documented signed query token in addition to staff authentication.
6. Use a disposable test tenant for write operations. Only documentation reads and unauthenticated security smoke checks run in the documentation test suite; no business service or database writes run.

## Coverage and verification

The inventory below contains 691 method/path operations, including every alias of multi-path mappings. Regenerate annotations/inventory with `node tools/document-api.cjs`. Runtime coverage is verified by `mvn -Dtest=OpenApiDocumentationTest test`, comparing the OpenAPI document to Spring MVC's registered handlers with mocked business dependencies and the real security configuration. This test also exports JSON/YAML to `docs/`.

Reusable error schemas describe the shared exception/security envelope; listed error statuses are possible platform errors, not a guarantee every operation raises every status. Permission descriptions identify source-visible checks, including dependent access services; conditional checks, ownership, tenant boundaries and feature subscriptions remain enforced by services. Map-based responses intentionally retain flexible object schemas because their implementation has no fixed DTO contract. No authenticated business workflow is claimed as tested by the documentation suite. Full deployment startup and database-backed behavior require the configured PostgreSQL and external services.

## Module inventory

### Appointments

| Module | Method | Endpoint | Authentication | Description |
|---|---|---|---|---|
| Appointments | GET | `/api/v1/appointment-types` | Staff JWT | list Appointment Type. Service authorization checks include APPOINTMENT_VIEW. Checks may depend on request data and tenant scope. |
| Appointments | POST | `/api/v1/appointment-types` | Staff JWT | create Appointment Type. Service authorization checks include APPOINTMENT_TYPE_MANAGE. Checks may depend on request data and tenant scope. |
| Appointments | GET | `/api/v1/appointment-types/{id}` | Staff JWT | get Appointment Type. Service authorization checks include APPOINTMENT_VIEW. Checks may depend on request data and tenant scope. |
| Appointments | PUT | `/api/v1/appointment-types/{id}` | Staff JWT | update Appointment Type. Service authorization checks include APPOINTMENT_TYPE_MANAGE. Checks may depend on request data and tenant scope. |
| Appointments | GET | `/api/v1/appointments` | Staff JWT | list Appointment. Service authorization checks include APPOINTMENT_VIEW. Checks may depend on request data and tenant scope. |
| Appointments | POST | `/api/v1/appointments` | Staff JWT | create Appointment. Service authorization checks include APPOINTMENT_CREATE. Checks may depend on request data and tenant scope. |
| Appointments | GET | `/api/v1/appointments/{id}` | Staff JWT | get Appointment. Service authorization checks include APPOINTMENT_VIEW. Checks may depend on request data and tenant scope. |
| Appointments | PUT | `/api/v1/appointments/{id}` | Staff JWT | update Appointment. Service authorization checks include APPOINTMENT_UPDATE. Checks may depend on request data and tenant scope. |
| Appointments | POST | `/api/v1/appointments/{id}/cancel` | Staff JWT | cancel Appointment. Subject to service authorization, tenant scope and subscription feature checks. |
| Appointments | POST | `/api/v1/appointments/{id}/check-in` | Staff JWT | check In Appointment. Subject to service authorization, tenant scope and subscription feature checks. |
| Appointments | POST | `/api/v1/appointments/{id}/complete` | Staff JWT | complete Appointment. Subject to service authorization, tenant scope and subscription feature checks. |
| Appointments | POST | `/api/v1/appointments/{id}/confirm` | Staff JWT | confirm Appointment. Subject to service authorization, tenant scope and subscription feature checks. |
| Appointments | POST | `/api/v1/appointments/{id}/no-show` | Staff JWT | no Show Appointment. Subject to service authorization, tenant scope and subscription feature checks. |
| Appointments | POST | `/api/v1/appointments/{id}/status` | Staff JWT | update Status Appointment. Service authorization checks include CANCELLED. Checks may depend on request data and tenant scope. |
| Appointments | GET | `/api/v1/appointments/available-slots` | Staff JWT | available Slots Appointment. Service authorization checks include APPOINTMENT_CREATE. Checks may depend on request data and tenant scope. |
| Appointments | GET | `/api/v1/appointments/consultation-fee` | Staff JWT | consultation Fee Appointment. Service authorization checks include APPOINTMENT_CREATE. Checks may depend on request data and tenant scope. |
| Appointments | GET | `/api/v1/doctor-fees/follow-up-eligibility` | Staff JWT | eligibility Follow Up Eligibility. Service authorization checks include APPOINTMENT_CREATE. Checks may depend on request data and tenant scope. |
| Appointments | POST | `/api/v1/doctor-fees/follow-up-restrictions` | Staff JWT | restrict Follow Up Eligibility. Service authorization checks include DOCTOR. Checks may depend on request data and tenant scope. |

### Audit

| Module | Method | Endpoint | Authentication | Description |
|---|---|---|---|---|
| Audit | GET | `/api/v1/audit-logs` | Staff JWT | list Audit. Service authorization checks include AUDIT_VIEW. Checks may depend on request data and tenant scope. |

### Authentication

| Module | Method | Endpoint | Authentication | Description |
|---|---|---|---|---|
| Authentication | POST | `/api/v1/auth/change-password` | Staff JWT | change Password Auth. Subject to service authorization, tenant scope and subscription feature checks. |
| Authentication | POST | `/api/v1/auth/forgot-password` | Public | forgot Password Auth. |
| Authentication | POST | `/api/v1/auth/login` | Public | login Auth. |
| Authentication | POST | `/api/v1/auth/logout` | Staff JWT | logout Auth. Subject to service authorization, tenant scope and subscription feature checks. |
| Authentication | POST | `/api/v1/auth/logout-all` | Staff JWT | logout All Auth. Subject to service authorization, tenant scope and subscription feature checks. |
| Authentication | POST | `/api/v1/auth/mfa/disable` | Staff JWT | disable Mfa Auth. Subject to service authorization, tenant scope and subscription feature checks. |
| Authentication | POST | `/api/v1/auth/mfa/enable` | Staff JWT | enable Mfa Auth. Subject to service authorization, tenant scope and subscription feature checks. |
| Authentication | POST | `/api/v1/auth/mfa/recovery-codes` | Staff JWT | generate Recovery Codes Auth. Subject to service authorization, tenant scope and subscription feature checks. |
| Authentication | POST | `/api/v1/auth/mfa/setup` | Staff JWT | setup Mfa Auth. Subject to service authorization, tenant scope and subscription feature checks. |
| Authentication | POST | `/api/v1/auth/refresh` | Public | refresh Auth. |
| Authentication | POST | `/api/v1/auth/reset-password` | Public | reset Password Auth. |
| Authentication | GET | `/api/v1/auth/sessions` | Staff JWT | sessions Auth. Subject to service authorization, tenant scope and subscription feature checks. |
| Authentication | DELETE | `/api/v1/auth/sessions/{sessionId}` | Staff JWT | revoke Session Auth. Subject to service authorization, tenant scope and subscription feature checks. |
| Authentication | GET | `/api/v1/auth/tenant-context` | Staff JWT | tenant Context Auth. Subject to service authorization, tenant scope and subscription feature checks. |
| Authentication | GET | `/api/v1/me` | Staff JWT | me Me. Subject to service authorization, tenant scope and subscription feature checks. |
| Authentication | GET | `/api/v1/me/branches` | Staff JWT | branches Me. Subject to service authorization, tenant scope and subscription feature checks. |
| Authentication | POST | `/api/v1/me/branches/{branchId}/select` | Staff JWT | select Branch Me. Subject to service authorization, tenant scope and subscription feature checks. |
| Authentication | GET | `/api/v1/me/features` | Staff JWT | features Me. Subject to service authorization, tenant scope and subscription feature checks. |
| Authentication | GET | `/api/v1/me/permissions` | Staff JWT | permissions Me. Subject to service authorization, tenant scope and subscription feature checks. |

### Branches

| Module | Method | Endpoint | Authentication | Description |
|---|---|---|---|---|
| Branches | GET | `/api/v1/branches` | Staff JWT | list Branch. Service authorization checks include BRANCH_VIEW. Checks may depend on request data and tenant scope. |
| Branches | POST | `/api/v1/branches` | Staff JWT | create Branch. Service authorization checks include BRANCH_CREATE. Checks may depend on request data and tenant scope. |
| Branches | GET | `/api/v1/branches/{branchId}/settings` | Staff JWT | get Branch Setting. Service authorization checks include BRANCH_VIEW. Checks may depend on request data and tenant scope. |
| Branches | PUT | `/api/v1/branches/{branchId}/settings` | Staff JWT | update Branch Setting. Service authorization checks include BRANCH_UPDATE. Checks may depend on request data and tenant scope. |
| Branches | GET | `/api/v1/branches/{id}` | Staff JWT | get Branch. Service authorization checks include BRANCH_VIEW. Checks may depend on request data and tenant scope. |
| Branches | PUT | `/api/v1/branches/{id}` | Staff JWT | update Branch. Service authorization checks include BRANCH_UPDATE. Checks may depend on request data and tenant scope. |
| Branches | PATCH | `/api/v1/branches/{id}/status` | Staff JWT | change Status Branch. Service authorization checks include BRANCH_UPDATE. Checks may depend on request data and tenant scope. |

### Clinical Care

| Module | Method | Endpoint | Authentication | Description |
|---|---|---|---|---|
| Clinical Care | PUT | `/api/v1/clinical-notes/{noteId}` | Staff JWT | update Clinical Note. Service authorization checks include CONSULTATION_CREATE. Checks may depend on request data and tenant scope. |
| Clinical Care | POST | `/api/v1/clinical-notes/{noteId}/amend` | Staff JWT | amend Clinical Note. Service authorization checks include CONSULTATION_AMEND. Checks may depend on request data and tenant scope. |
| Clinical Care | POST | `/api/v1/clinical-notes/{noteId}/finalize` | Staff JWT | finalize Clinical Note. Service authorization checks include CONSULTATION_COMPLETE. Checks may depend on request data and tenant scope. |
| Clinical Care | GET | `/api/v1/consultations/{consultationId}` | Staff JWT | get Consultation. Subject to service authorization, tenant scope and subscription feature checks. |
| Clinical Care | PUT | `/api/v1/consultations/{consultationId}` | Staff JWT | update Consultation. Subject to service authorization, tenant scope and subscription feature checks. |
| Clinical Care | POST | `/api/v1/consultations/{consultationId}/amend` | Staff JWT | amend Consultation. Subject to service authorization, tenant scope and subscription feature checks. |
| Clinical Care | POST | `/api/v1/consultations/{consultationId}/complete` | Staff JWT | complete Consultation. Subject to service authorization, tenant scope and subscription feature checks. |
| Clinical Care | GET | `/api/v1/consultations/{consultationId}/notes` | Staff JWT | list By Consultation Clinical Note. Service authorization checks include OPD_VIEW. Checks may depend on request data and tenant scope. |
| Clinical Care | POST | `/api/v1/consultations/{consultationId}/notes` | Staff JWT | create Clinical Note. Service authorization checks include CONSULTATION_CREATE. Checks may depend on request data and tenant scope. |
| Clinical Care | DELETE | `/api/v1/diagnoses/{diagnosisId}` | Staff JWT | delete Diagnosis. Subject to service authorization, tenant scope and subscription feature checks. |
| Clinical Care | PUT | `/api/v1/diagnoses/{diagnosisId}` | Staff JWT | update Diagnosis. Subject to service authorization, tenant scope and subscription feature checks. |
| Clinical Care | GET | `/api/v1/diagnosis-masters` | Staff JWT | list Diagnosis Master. Subject to service authorization, tenant scope and subscription feature checks. |
| Clinical Care | POST | `/api/v1/diagnosis-masters` | Staff JWT | create Diagnosis Master. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| Clinical Care | GET | `/api/v1/diagnosis-masters/{id}` | Staff JWT | get Diagnosis Master. Subject to service authorization, tenant scope and subscription feature checks. |
| Clinical Care | PUT | `/api/v1/diagnosis-masters/{id}` | Staff JWT | update Diagnosis Master. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| Clinical Care | GET | `/api/v1/opd-visits/{visitId}/consultations` | Staff JWT | list Consultation. Subject to service authorization, tenant scope and subscription feature checks. |
| Clinical Care | POST | `/api/v1/opd-visits/{visitId}/consultations` | Staff JWT | create Consultation. Subject to service authorization, tenant scope and subscription feature checks. |
| Clinical Care | GET | `/api/v1/opd-visits/{visitId}/diagnoses` | Staff JWT | list Diagnosis. Subject to service authorization, tenant scope and subscription feature checks. |
| Clinical Care | POST | `/api/v1/opd-visits/{visitId}/diagnoses` | Staff JWT | create Diagnosis. Subject to service authorization, tenant scope and subscription feature checks. |
| Clinical Care | GET | `/api/v1/opd-visits/{visitId}/prescriptions` | Staff JWT | list Prescription. Subject to service authorization, tenant scope and subscription feature checks. |
| Clinical Care | POST | `/api/v1/opd-visits/{visitId}/prescriptions` | Staff JWT | create Prescription. Subject to service authorization, tenant scope and subscription feature checks. |
| Clinical Care | GET | `/api/v1/opd/visits/{visitId}/clinical-notes` | Staff JWT | list By Visit Clinical Note. Service authorization checks include OPD_VIEW. Checks may depend on request data and tenant scope. |
| Clinical Care | POST | `/api/v1/opd/visits/{visitId}/clinical-notes` | Staff JWT | create By Visit Clinical Note. Service authorization checks include CONSULTATION_CREATE. Checks may depend on request data and tenant scope. |
| Clinical Care | GET | `/api/v1/opd/visits/{visitId}/consultation` | Staff JWT | list Consultation. Subject to service authorization, tenant scope and subscription feature checks. |
| Clinical Care | POST | `/api/v1/opd/visits/{visitId}/consultation` | Staff JWT | create Consultation. Subject to service authorization, tenant scope and subscription feature checks. |
| Clinical Care | GET | `/api/v1/opd/visits/{visitId}/diagnoses` | Staff JWT | list Diagnosis. Subject to service authorization, tenant scope and subscription feature checks. |
| Clinical Care | POST | `/api/v1/opd/visits/{visitId}/diagnoses` | Staff JWT | create Diagnosis. Subject to service authorization, tenant scope and subscription feature checks. |
| Clinical Care | GET | `/api/v1/opd/visits/{visitId}/prescriptions` | Staff JWT | list Prescription. Subject to service authorization, tenant scope and subscription feature checks. |
| Clinical Care | POST | `/api/v1/opd/visits/{visitId}/prescriptions` | Staff JWT | create Prescription. Subject to service authorization, tenant scope and subscription feature checks. |
| Clinical Care | POST | `/api/v1/prescriptions/{id}/activate` | Staff JWT | activate Prescription. Subject to service authorization, tenant scope and subscription feature checks. |
| Clinical Care | POST | `/api/v1/prescriptions/{id}/cancel` | Staff JWT | cancel Prescription. Subject to service authorization, tenant scope and subscription feature checks. |
| Clinical Care | POST | `/api/v1/prescriptions/{id}/complete` | Staff JWT | complete Prescription. Subject to service authorization, tenant scope and subscription feature checks. |
| Clinical Care | GET | `/api/v1/prescriptions/{prescriptionId}` | Staff JWT | get Prescription. Subject to service authorization, tenant scope and subscription feature checks. |
| Clinical Care | PUT | `/api/v1/prescriptions/{prescriptionId}` | Staff JWT | update Prescription. Subject to service authorization, tenant scope and subscription feature checks. |

### DICOM & PACS

| Module | Method | Endpoint | Authentication | Description |
|---|---|---|---|---|
| DICOM & PACS | GET | `/api/v1/dicom/health` | Staff JWT | health Pacs. Service authorization checks include PACS_HEALTH_VIEW. Checks may depend on request data and tenant scope. |
| DICOM & PACS | GET | `/api/v1/dicom/series/{seriesId}/instances` | Staff JWT | list Instances By Series Pacs. Service authorization checks include PACS_VIEW. Checks may depend on request data and tenant scope. |
| DICOM & PACS | GET | `/api/v1/dicom/studies` | Staff JWT | list By Radiology Study Pacs. Service authorization checks include PACS_VIEW. Checks may depend on request data and tenant scope. |
| DICOM & PACS | POST | `/api/v1/dicom/studies` | Staff JWT | register Study Pacs. Service authorization checks include PACS_STUDY_CREATE. Checks may depend on request data and tenant scope. |
| DICOM & PACS | GET | `/api/v1/dicom/studies/{dicomStudyId}` | Staff JWT | get Study Pacs. Service authorization checks include PACS_VIEW. Checks may depend on request data and tenant scope. |
| DICOM & PACS | POST | `/api/v1/dicom/studies/{dicomStudyId}/instances` | Staff JWT | fetch Instance Pacs. Service authorization checks include PACS_STUDY_SYNC. Checks may depend on request data and tenant scope. |
| DICOM & PACS | GET | `/api/v1/dicom/studies/{dicomStudyId}/series` | Staff JWT | list Series Pacs. Service authorization checks include PACS_VIEW. Checks may depend on request data and tenant scope. |
| DICOM & PACS | GET | `/api/v1/dicom/studies/{dicomStudyId}/series/{seriesInstanceUid}/instances` | Staff JWT | list Instances Pacs. Service authorization checks include PACS_VIEW. Checks may depend on request data and tenant scope. |
| DICOM & PACS | POST | `/api/v1/dicom/studies/{dicomStudyId}/sync` | Staff JWT | sync Study Pacs. Service authorization checks include PACS_STUDY_SYNC. Checks may depend on request data and tenant scope. |
| DICOM & PACS | GET | `/api/v1/dicom/studies/{dicomStudyId}/viewer` | Staff JWT | get Viewer Url Pacs. Service authorization checks include PACS_VIEW. Checks may depend on request data and tenant scope. |
| DICOM & PACS | GET | `/api/v1/pacs/health` | Staff JWT | health Pacs. Service authorization checks include PACS_HEALTH_VIEW. Checks may depend on request data and tenant scope. |
| DICOM & PACS | GET | `/api/v1/pacs/series/{seriesId}/instances` | Staff JWT | list Instances By Series Pacs. Service authorization checks include PACS_VIEW. Checks may depend on request data and tenant scope. |
| DICOM & PACS | GET | `/api/v1/pacs/studies` | Staff JWT | list By Radiology Study Pacs. Service authorization checks include PACS_VIEW. Checks may depend on request data and tenant scope. |
| DICOM & PACS | POST | `/api/v1/pacs/studies` | Staff JWT | register Study Pacs. Service authorization checks include PACS_STUDY_CREATE. Checks may depend on request data and tenant scope. |
| DICOM & PACS | GET | `/api/v1/pacs/studies/{dicomStudyId}` | Staff JWT | get Study Pacs. Service authorization checks include PACS_VIEW. Checks may depend on request data and tenant scope. |
| DICOM & PACS | POST | `/api/v1/pacs/studies/{dicomStudyId}/instances` | Staff JWT | fetch Instance Pacs. Service authorization checks include PACS_STUDY_SYNC. Checks may depend on request data and tenant scope. |
| DICOM & PACS | GET | `/api/v1/pacs/studies/{dicomStudyId}/series` | Staff JWT | list Series Pacs. Service authorization checks include PACS_VIEW. Checks may depend on request data and tenant scope. |
| DICOM & PACS | GET | `/api/v1/pacs/studies/{dicomStudyId}/series/{seriesInstanceUid}/instances` | Staff JWT | list Instances Pacs. Service authorization checks include PACS_VIEW. Checks may depend on request data and tenant scope. |
| DICOM & PACS | POST | `/api/v1/pacs/studies/{dicomStudyId}/sync` | Staff JWT | sync Study Pacs. Service authorization checks include PACS_STUDY_SYNC. Checks may depend on request data and tenant scope. |
| DICOM & PACS | GET | `/api/v1/pacs/studies/{dicomStudyId}/viewer` | Staff JWT | get Viewer Url Pacs. Service authorization checks include PACS_VIEW. Checks may depend on request data and tenant scope. |
| DICOM & PACS | POST | `/api/v1/webhooks/pacs` | Signed HMAC callback | process Notification Pacs Webhook. Service authorization checks include PACS_STUDY_SYNC. Checks may depend on request data and tenant scope. Signed callback: HMAC-SHA256 over timestamp + dot + exact JSON bytes; timestamp must be within 300 seconds. |

### Doctors

| Module | Method | Endpoint | Authentication | Description |
|---|---|---|---|---|
| Doctors | GET | `/api/v1/doctors` | Staff JWT | list Doctor Profile. Service authorization checks include DOCTOR_VIEW. Checks may depend on request data and tenant scope. |
| Doctors | POST | `/api/v1/doctors` | Staff JWT | create Doctor Profile. Service authorization checks include DOCTOR_CREATE. Checks may depend on request data and tenant scope. |
| Doctors | GET | `/api/v1/doctors/{doctorId}/blocked-slots` | Staff JWT | list Doctor Blocked Slot. Subject to service authorization, tenant scope and subscription feature checks. |
| Doctors | POST | `/api/v1/doctors/{doctorId}/blocked-slots` | Staff JWT | create Doctor Blocked Slot. Service authorization checks include DOCTOR_UPDATE. Checks may depend on request data and tenant scope. |
| Doctors | DELETE | `/api/v1/doctors/{doctorId}/blocked-slots/{slotId}` | Staff JWT | delete Doctor Blocked Slot. Service authorization checks include DOCTOR_UPDATE. Checks may depend on request data and tenant scope. |
| Doctors | GET | `/api/v1/doctors/{doctorId}/fees` | Staff JWT | list Doctor Fee. Subject to service authorization, tenant scope and subscription feature checks. |
| Doctors | POST | `/api/v1/doctors/{doctorId}/fees` | Staff JWT | create Doctor Fee. Service authorization checks include DOCTOR_UPDATE, HOSPITAL_OWNER. Checks may depend on request data and tenant scope. |
| Doctors | PUT | `/api/v1/doctors/{doctorId}/fees/{feeId}` | Staff JWT | update Doctor Fee. Service authorization checks include DOCTOR_UPDATE, HOSPITAL_OWNER. Checks may depend on request data and tenant scope. |
| Doctors | PATCH | `/api/v1/doctors/{doctorId}/fees/{feeId}/status` | Staff JWT | update Status Doctor Fee. Service authorization checks include DOCTOR_UPDATE, HOSPITAL_OWNER. Checks may depend on request data and tenant scope. |
| Doctors | GET | `/api/v1/doctors/{doctorId}/leaves` | Staff JWT | list Doctor Leave. Subject to service authorization, tenant scope and subscription feature checks. |
| Doctors | POST | `/api/v1/doctors/{doctorId}/leaves` | Staff JWT | create Doctor Leave. Service authorization checks include DOCTOR_UPDATE. Checks may depend on request data and tenant scope. |
| Doctors | DELETE | `/api/v1/doctors/{doctorId}/leaves/{leaveId}` | Staff JWT | delete Doctor Leave. Service authorization checks include DOCTOR_UPDATE. Checks may depend on request data and tenant scope. |
| Doctors | GET | `/api/v1/doctors/{doctorId}/schedules` | Staff JWT | list Doctor Schedule. Subject to service authorization, tenant scope and subscription feature checks. |
| Doctors | POST | `/api/v1/doctors/{doctorId}/schedules` | Staff JWT | create Doctor Schedule. Service authorization checks include DOCTOR_UPDATE. Checks may depend on request data and tenant scope. |
| Doctors | DELETE | `/api/v1/doctors/{doctorId}/schedules/{scheduleId}` | Staff JWT | delete Doctor Schedule. Service authorization checks include DOCTOR_UPDATE. Checks may depend on request data and tenant scope. |
| Doctors | PUT | `/api/v1/doctors/{doctorId}/schedules/{scheduleId}` | Staff JWT | update Doctor Schedule. Service authorization checks include DOCTOR_UPDATE. Checks may depend on request data and tenant scope. |
| Doctors | GET | `/api/v1/doctors/{id}` | Staff JWT | get Doctor Profile. Subject to service authorization, tenant scope and subscription feature checks. |
| Doctors | PUT | `/api/v1/doctors/{id}` | Staff JWT | update Doctor Profile. Service authorization checks include DOCTOR_UPDATE. Checks may depend on request data and tenant scope. |
| Doctors | PATCH | `/api/v1/doctors/{id}/status` | Staff JWT | update Status Doctor Profile. Service authorization checks include DOCTOR_UPDATE. Checks may depend on request data and tenant scope. |

### Documents

| Module | Method | Endpoint | Authentication | Description |
|---|---|---|---|---|
| Documents | GET | `/api/v1/documents` | Staff JWT | list Document. Service authorization checks include DOCUMENT_VIEW. Checks may depend on request data and tenant scope. |
| Documents | POST | `/api/v1/documents` | Staff JWT | create Document. Service authorization checks include DOCUMENT_UPLOAD. Checks may depend on request data and tenant scope. |
| Documents | GET | `/api/v1/documents/{documentId}` | Staff JWT | get Document. Service authorization checks include DOCUMENT_VIEW. Checks may depend on request data and tenant scope. |
| Documents | POST | `/api/v1/documents/{documentId}/archive` | Staff JWT | archive Document. Service authorization checks include DOCUMENT_DELETE. Checks may depend on request data and tenant scope. |
| Documents | GET | `/api/v1/documents/{documentId}/content` | Staff JWT | content Document. Service authorization checks include DOCUMENT_DOWNLOAD. Checks may depend on request data and tenant scope. |
| Documents | GET | `/api/v1/documents/{documentId}/download` | Staff JWT | download Document. Service authorization checks include DOCUMENT_DOWNLOAD. Checks may depend on request data and tenant scope. |
| Documents | POST | `/api/v1/documents/{documentId}/download` | Staff JWT | issue Download Document. Service authorization checks include DOCUMENT_DOWNLOAD. Checks may depend on request data and tenant scope. |
| Documents | GET | `/api/v1/documents/{documentId}/versions` | Staff JWT | list Versions Document. Service authorization checks include DOCUMENT_VIEW. Checks may depend on request data and tenant scope. |
| Documents | POST | `/api/v1/documents/{documentId}/versions` | Staff JWT | add Version Document. Service authorization checks include DOCUMENT_UPLOAD. Checks may depend on request data and tenant scope. |
| Documents | GET | `/api/v1/documents/entity` | Staff JWT | list For Entity Document. Service authorization checks include DOCUMENT_VIEW. Checks may depend on request data and tenant scope. |
| Documents | GET | `/api/v1/documents/patients/{patientId}` | Staff JWT | list For Patient Document. Service authorization checks include DOCUMENT_VIEW. Checks may depend on request data and tenant scope. |

### Emergency Access

| Module | Method | Endpoint | Authentication | Description |
|---|---|---|---|---|
| Emergency Access | POST | `/api/v1/security/break-glass` | Staff JWT | grant Break Glass. Service authorization checks include BREAK_GLASS_REQUEST. Checks may depend on request data and tenant scope. |
| Emergency Access | DELETE | `/api/v1/security/break-glass/{id}` | Staff JWT | revoke Break Glass. Service authorization checks include BREAK_GLASS_REQUEST. Checks may depend on request data and tenant scope. |
| Emergency Access | GET | `/api/v1/security/break-glass/active` | Staff JWT | active Break Glass. Subject to service authorization, tenant scope and subscription feature checks. |

### hospitaladmin

| Module | Method | Endpoint | Authentication | Description |
|---|---|---|---|---|
| hospitaladmin | GET | `/api/v1/staff/dashboard` | Staff JWT | dashboard Hospital Admin Dashboard. Service authorization checks include HOSPITAL_ADMIN_DASHBOARD. Checks may depend on request data and tenant scope. |

### hospitalowner

| Module | Method | Endpoint | Authentication | Description |
|---|---|---|---|---|
| hospitalowner | GET | `/api/v1/owner/alerts` | Staff JWT | alerts Owner Dashboard. Subject to service authorization, tenant scope and subscription feature checks. |
| hospitalowner | GET | `/api/v1/owner/available-branch-plans` | Staff JWT | available Branch Plans Owner Dashboard. Subject to service authorization, tenant scope and subscription feature checks. |
| hospitalowner | GET | `/api/v1/owner/dashboard` | Staff JWT | dashboard Owner Dashboard. Subject to service authorization, tenant scope and subscription feature checks. |
| hospitalowner | GET | `/api/v1/owner/monitoring/doctors` | Staff JWT | doctors Owner Monitoring. Subject to service authorization, tenant scope and subscription feature checks. |
| hospitalowner | GET | `/api/v1/owner/monitoring/opd-ipd` | Staff JWT | opd Ipd Owner Monitoring. Subject to service authorization, tenant scope and subscription feature checks. |
| hospitalowner | GET | `/api/v1/owner/organization` | Staff JWT | organization Owner Dashboard. Subject to service authorization, tenant scope and subscription feature checks. |
| hospitalowner | GET | `/api/v1/owner/reports` | Staff JWT | reports Owner Dashboard. Subject to service authorization, tenant scope and subscription feature checks. |
| hospitalowner | GET | `/api/v1/owner/subscriptions` | Staff JWT | subscriptions Owner Dashboard. Subject to service authorization, tenant scope and subscription feature checks. |

### Inpatient Care

| Module | Method | Endpoint | Authentication | Description |
|---|---|---|---|---|
| Inpatient Care | GET | `/api/v1/admission-types` | Staff JWT | list Admission Type. Subject to service authorization, tenant scope and subscription feature checks. |
| Inpatient Care | POST | `/api/v1/admission-types` | Staff JWT | create Admission Type. Subject to service authorization, tenant scope and subscription feature checks. |
| Inpatient Care | GET | `/api/v1/admission-types/{id}` | Staff JWT | get Admission Type. Subject to service authorization, tenant scope and subscription feature checks. |
| Inpatient Care | PUT | `/api/v1/admission-types/{id}` | Staff JWT | update Admission Type. Subject to service authorization, tenant scope and subscription feature checks. |
| Inpatient Care | GET | `/api/v1/admissions` | Staff JWT | list Admission. Subject to service authorization, tenant scope and subscription feature checks. |
| Inpatient Care | POST | `/api/v1/admissions` | Staff JWT | create Admission. Service authorization checks include IPD_ADMISSION_CREATE, IPD_BED_ASSIGN. Checks may depend on request data and tenant scope. |
| Inpatient Care | GET | `/api/v1/admissions/{id}` | Staff JWT | get Admission. Subject to service authorization, tenant scope and subscription feature checks. |
| Inpatient Care | PUT | `/api/v1/admissions/{id}` | Staff JWT | update Admission. Service authorization checks include IPD_ADMISSION_UPDATE. Checks may depend on request data and tenant scope. |
| Inpatient Care | POST | `/api/v1/admissions/{id}/bed-assignment` | Staff JWT | assign Bed Admission. Service authorization checks include IPD_BED_ASSIGN. Checks may depend on request data and tenant scope. |
| Inpatient Care | POST | `/api/v1/admissions/{id}/bed-release` | Staff JWT | release Bed Admission. Service authorization checks include IPD_BED_RELEASE. Checks may depend on request data and tenant scope. |
| Inpatient Care | POST | `/api/v1/admissions/{id}/bed-transfer` | Staff JWT | transfer Bed Admission. Service authorization checks include IPD_BED_TRANSFER. Checks may depend on request data and tenant scope. |
| Inpatient Care | GET | `/api/v1/admissions/{id}/discharge` | Staff JWT | get Discharge Admission. Subject to service authorization, tenant scope and subscription feature checks. |
| Inpatient Care | POST | `/api/v1/admissions/{id}/discharge` | Staff JWT | create Discharge Admission. Subject to service authorization, tenant scope and subscription feature checks. |
| Inpatient Care | GET | `/api/v1/admissions/{id}/doctors` | Staff JWT | list Doctors Admission. Subject to service authorization, tenant scope and subscription feature checks. |
| Inpatient Care | POST | `/api/v1/admissions/{id}/doctors` | Staff JWT | add Doctor Admission. Subject to service authorization, tenant scope and subscription feature checks. |
| Inpatient Care | DELETE | `/api/v1/admissions/{id}/doctors/{doctorId}` | Staff JWT | remove Doctor Admission. Subject to service authorization, tenant scope and subscription feature checks. |
| Inpatient Care | POST | `/api/v1/admissions/{id}/status` | Staff JWT | change Status Admission. Subject to service authorization, tenant scope and subscription feature checks. |
| Inpatient Care | GET | `/api/v1/beds` | Staff JWT | list Bed. Subject to service authorization, tenant scope and subscription feature checks. |
| Inpatient Care | POST | `/api/v1/beds` | Staff JWT | create Bed. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope. |
| Inpatient Care | GET | `/api/v1/beds/{id}` | Staff JWT | get Bed. Subject to service authorization, tenant scope and subscription feature checks. |
| Inpatient Care | PUT | `/api/v1/beds/{id}` | Staff JWT | update Bed. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope. |
| Inpatient Care | POST | `/api/v1/beds/{id}/cleaning-complete` | Staff JWT | complete Cleaning Bed. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope. |
| Inpatient Care | GET | `/api/v1/beds/available` | Staff JWT | available Bed. Subject to service authorization, tenant scope and subscription feature checks. |
| Inpatient Care | POST | `/api/v1/beds/bulk` | Staff JWT | create Bulk Bed. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope. |
| Inpatient Care | GET | `/api/v1/beds/options` | Staff JWT | options Bed. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope. |
| Inpatient Care | POST | `/api/v1/discharges/{dischargeId}/finalize` | Staff JWT | finalize Discharge. Subject to service authorization, tenant scope and subscription feature checks. |
| Inpatient Care | GET | `/api/v1/rooms` | Staff JWT | list Room. Subject to service authorization, tenant scope and subscription feature checks. |
| Inpatient Care | POST | `/api/v1/rooms` | Staff JWT | create Room. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope. |
| Inpatient Care | GET | `/api/v1/rooms/{id}` | Staff JWT | get Room. Subject to service authorization, tenant scope and subscription feature checks. |
| Inpatient Care | PUT | `/api/v1/rooms/{id}` | Staff JWT | update Room. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope. |
| Inpatient Care | POST | `/api/v1/rooms/bulk` | Staff JWT | create Bulk Room. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope. |
| Inpatient Care | GET | `/api/v1/wards` | Staff JWT | list Ward. Subject to service authorization, tenant scope and subscription feature checks. |
| Inpatient Care | POST | `/api/v1/wards` | Staff JWT | create Ward. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope. |
| Inpatient Care | GET | `/api/v1/wards/{id}` | Staff JWT | get Ward. Subject to service authorization, tenant scope and subscription feature checks. |
| Inpatient Care | PUT | `/api/v1/wards/{id}` | Staff JWT | update Ward. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope. |

### invitation

| Module | Method | Endpoint | Authentication | Description |
|---|---|---|---|---|
| invitation | GET | `/api/v1/invitations` | Staff JWT | list Hospital Owner Invitation. Subject to service authorization, tenant scope and subscription feature checks. |
| invitation | POST | `/api/v1/invitations` | Staff JWT | create Hospital Owner Invitation. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| invitation | POST | `/api/v1/invitations/{id}/resend` | Staff JWT | resend Hospital Owner Invitation. Subject to service authorization, tenant scope and subscription feature checks. |
| invitation | POST | `/api/v1/invitations/{id}/revoke` | Staff JWT | revoke Hospital Owner Invitation. Subject to service authorization, tenant scope and subscription feature checks. |
| invitation | POST | `/api/v1/invitations/accept` | Staff JWT | accept Hospital Owner Invitation. Subject to service authorization, tenant scope and subscription feature checks. |
| invitation | GET | `/api/v1/invitations/validate` | Staff JWT | validate Hospital Owner Invitation. Subject to service authorization, tenant scope and subscription feature checks. |

### ipdpackage

| Module | Method | Endpoint | Authentication | Description |
|---|---|---|---|---|
| ipdpackage | GET | `/api/v1/hospital-admin/ipd-package-options` | Staff JWT | options Ipd Package Options. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope. |
| ipdpackage | GET | `/api/v1/hospital-admin/ipd-packages` | Staff JWT | list Ipd Package. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope. |
| ipdpackage | POST | `/api/v1/hospital-admin/ipd-packages` | Staff JWT | create Ipd Package. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope. |
| ipdpackage | GET | `/api/v1/hospital-admin/ipd-packages/{id}` | Staff JWT | get Ipd Package. Subject to service authorization, tenant scope and subscription feature checks. |
| ipdpackage | POST | `/api/v1/hospital-admin/ipd-packages/{id}/duplicate` | Staff JWT | duplicate Ipd Package. Subject to service authorization, tenant scope and subscription feature checks. |
| ipdpackage | PATCH | `/api/v1/hospital-admin/ipd-packages/{id}/status` | Staff JWT | status Ipd Package. Subject to service authorization, tenant scope and subscription feature checks. |
| ipdpackage | GET | `/api/v1/hospital-admin/ipd-packages/{id}/versions` | Staff JWT | history Ipd Package. Subject to service authorization, tenant scope and subscription feature checks. |
| ipdpackage | POST | `/api/v1/hospital-admin/ipd-packages/{id}/versions` | Staff JWT | version Ipd Package. Subject to service authorization, tenant scope and subscription feature checks. |

### Laboratory

| Module | Method | Endpoint | Authentication | Description |
|---|---|---|---|---|
| Laboratory | GET | `/api/v1/lab-orders` | Staff JWT | list Lab Order. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | POST | `/api/v1/lab-orders` | Staff JWT | create Lab Order. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | GET | `/api/v1/lab-orders/{id}` | Staff JWT | get Lab Order. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | POST | `/api/v1/lab-orders/{id}/cancel` | Staff JWT | cancel Lab Order. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | PUT | `/api/v1/lab-orders/{id}/status` | Staff JWT | update Status Lab Order. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | GET | `/api/v1/lab-reports/order/{labOrderId}` | Staff JWT | get By Order Lab Report. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | POST | `/api/v1/lab-reports/order/{labOrderId}/generate` | Staff JWT | generate Lab Report. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | GET | `/api/v1/lab-reports/orders/{labOrderId}/report` | Staff JWT | get By Order Lab Report. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | POST | `/api/v1/lab-reports/orders/{labOrderId}/report/generate` | Staff JWT | generate Lab Report. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | POST | `/api/v1/lab-reports/reports/{reportId}/amend` | Staff JWT | amend Report Lab Report. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | POST | `/api/v1/lab-reports/reports/{reportId}/finalize` | Staff JWT | finalize Report Lab Report. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | POST | `/api/v1/lab-results/{id}/amend` | Staff JWT | amend Lab Result. Service authorization checks include LAB_RESULT_AMEND. Checks may depend on request data and tenant scope. |
| Laboratory | PUT | `/api/v1/lab-results/{id}/amend` | Staff JWT | amend Lab Result. Service authorization checks include LAB_RESULT_AMEND. Checks may depend on request data and tenant scope. |
| Laboratory | POST | `/api/v1/lab-results/{id}/finalize` | Staff JWT | finalize Lab Result. Service authorization checks include LAB_RESULT_FINALIZE. Checks may depend on request data and tenant scope. |
| Laboratory | PUT | `/api/v1/lab-results/{id}/finalize` | Staff JWT | finalize Lab Result. Service authorization checks include LAB_RESULT_FINALIZE. Checks may depend on request data and tenant scope. |
| Laboratory | POST | `/api/v1/lab-results/{id}/verify` | Staff JWT | verify Lab Result. Service authorization checks include LAB_RESULT_VERIFY. Checks may depend on request data and tenant scope. |
| Laboratory | PUT | `/api/v1/lab-results/{id}/verify` | Staff JWT | verify Lab Result. Service authorization checks include LAB_RESULT_VERIFY. Checks may depend on request data and tenant scope. |
| Laboratory | GET | `/api/v1/lab-results/order-item/{labOrderItemId}` | Staff JWT | get By Order Item Lab Result. Service authorization checks include LAB_RESULT_VIEW. Checks may depend on request data and tenant scope. |
| Laboratory | POST | `/api/v1/lab-results/order-item/{labOrderItemId}/enter` | Staff JWT | enter Lab Result. Service authorization checks include LAB_RESULT_ENTER. Checks may depend on request data and tenant scope. |
| Laboratory | POST | `/api/v1/lab-results/order-items/{labOrderItemId}/results` | Staff JWT | enter Lab Result. Service authorization checks include LAB_RESULT_ENTER. Checks may depend on request data and tenant scope. |
| Laboratory | GET | `/api/v1/lab-results/order/{labOrderId}` | Staff JWT | list By Order Lab Result. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | GET | `/api/v1/lab-results/orders/{labOrderId}/results` | Staff JWT | list By Order Lab Result. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | POST | `/api/v1/lab-results/results/{id}/amend` | Staff JWT | amend Lab Result. Service authorization checks include LAB_RESULT_AMEND. Checks may depend on request data and tenant scope. |
| Laboratory | PUT | `/api/v1/lab-results/results/{id}/amend` | Staff JWT | amend Lab Result. Service authorization checks include LAB_RESULT_AMEND. Checks may depend on request data and tenant scope. |
| Laboratory | POST | `/api/v1/lab-results/results/{id}/finalize` | Staff JWT | finalize Lab Result. Service authorization checks include LAB_RESULT_FINALIZE. Checks may depend on request data and tenant scope. |
| Laboratory | PUT | `/api/v1/lab-results/results/{id}/finalize` | Staff JWT | finalize Lab Result. Service authorization checks include LAB_RESULT_FINALIZE. Checks may depend on request data and tenant scope. |
| Laboratory | POST | `/api/v1/lab-results/results/{id}/verify` | Staff JWT | verify Lab Result. Service authorization checks include LAB_RESULT_VERIFY. Checks may depend on request data and tenant scope. |
| Laboratory | PUT | `/api/v1/lab-results/results/{id}/verify` | Staff JWT | verify Lab Result. Service authorization checks include LAB_RESULT_VERIFY. Checks may depend on request data and tenant scope. |
| Laboratory | PUT | `/api/v1/lab-results/results/{resultId}` | Staff JWT | update Lab Result. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | POST | `/api/v1/lab-samples/{id}/receive` | Staff JWT | receive Lab Sample. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | PUT | `/api/v1/lab-samples/{id}/receive` | Staff JWT | receive Lab Sample. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | POST | `/api/v1/lab-samples/{id}/reject` | Staff JWT | reject Lab Sample. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | PUT | `/api/v1/lab-samples/{id}/reject` | Staff JWT | reject Lab Sample. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | GET | `/api/v1/lab-samples/order/{labOrderId}` | Staff JWT | list By Order Lab Sample. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | POST | `/api/v1/lab-samples/order/{labOrderId}` | Staff JWT | collect Lab Sample. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | POST | `/api/v1/lab-samples/orders/{labOrderId}/samples` | Staff JWT | collect Lab Sample. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | GET | `/api/v1/lab-samples/samples` | Staff JWT | list Lab Sample. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | POST | `/api/v1/lab-samples/samples/{id}/receive` | Staff JWT | receive Lab Sample. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | PUT | `/api/v1/lab-samples/samples/{id}/receive` | Staff JWT | receive Lab Sample. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | POST | `/api/v1/lab-samples/samples/{id}/reject` | Staff JWT | reject Lab Sample. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | PUT | `/api/v1/lab-samples/samples/{id}/reject` | Staff JWT | reject Lab Sample. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | POST | `/api/v1/lab-samples/samples/{sampleId}/collect` | Staff JWT | mark Collected Lab Sample. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | GET | `/api/v1/lab-test-masters` | Staff JWT | list Lab Test Master. Service authorization checks include DOCTOR, HOSPITAL_ADMIN, HOSPITAL_OWNER, LAB_STAFF, LAB_TECHNICIAN, RECEPTIONIST. Checks may depend on request data and tenant scope. |
| Laboratory | POST | `/api/v1/lab-test-masters` | Staff JWT | create Lab Test Master. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope. |
| Laboratory | DELETE | `/api/v1/lab-test-masters/{id}` | Staff JWT | delete Lab Test Master. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope. |
| Laboratory | GET | `/api/v1/lab-test-masters/{id}` | Staff JWT | get Lab Test Master. Service authorization checks include DOCTOR, HOSPITAL_ADMIN, HOSPITAL_OWNER, LAB_STAFF, LAB_TECHNICIAN, RECEPTIONIST. Checks may depend on request data and tenant scope. |
| Laboratory | PUT | `/api/v1/lab-test-masters/{id}` | Staff JWT | update Lab Test Master. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope. |
| Laboratory | PATCH | `/api/v1/lab-test-masters/{id}/status` | Staff JWT | update Status Lab Test Master. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope. |
| Laboratory | POST | `/api/v1/lab/{id}/amend` | Staff JWT | amend Lab Result. Service authorization checks include LAB_RESULT_AMEND. Checks may depend on request data and tenant scope. |
| Laboratory | PUT | `/api/v1/lab/{id}/amend` | Staff JWT | amend Lab Result. Service authorization checks include LAB_RESULT_AMEND. Checks may depend on request data and tenant scope. |
| Laboratory | POST | `/api/v1/lab/{id}/finalize` | Staff JWT | finalize Lab Result. Service authorization checks include LAB_RESULT_FINALIZE. Checks may depend on request data and tenant scope. |
| Laboratory | PUT | `/api/v1/lab/{id}/finalize` | Staff JWT | finalize Lab Result. Service authorization checks include LAB_RESULT_FINALIZE. Checks may depend on request data and tenant scope. |
| Laboratory | POST | `/api/v1/lab/{id}/receive` | Staff JWT | receive Lab Sample. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | PUT | `/api/v1/lab/{id}/receive` | Staff JWT | receive Lab Sample. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | POST | `/api/v1/lab/{id}/reject` | Staff JWT | reject Lab Sample. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | PUT | `/api/v1/lab/{id}/reject` | Staff JWT | reject Lab Sample. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | POST | `/api/v1/lab/{id}/verify` | Staff JWT | verify Lab Result. Service authorization checks include LAB_RESULT_VERIFY. Checks may depend on request data and tenant scope. |
| Laboratory | PUT | `/api/v1/lab/{id}/verify` | Staff JWT | verify Lab Result. Service authorization checks include LAB_RESULT_VERIFY. Checks may depend on request data and tenant scope. |
| Laboratory | GET | `/api/v1/lab/order-item/{labOrderItemId}` | Staff JWT | get By Order Item Lab Result. Service authorization checks include LAB_RESULT_VIEW. Checks may depend on request data and tenant scope. |
| Laboratory | POST | `/api/v1/lab/order-item/{labOrderItemId}/enter` | Staff JWT | enter Lab Result. Service authorization checks include LAB_RESULT_ENTER. Checks may depend on request data and tenant scope. |
| Laboratory | POST | `/api/v1/lab/order-items/{labOrderItemId}/results` | Staff JWT | enter Lab Result. Service authorization checks include LAB_RESULT_ENTER. Checks may depend on request data and tenant scope. |
| Laboratory | GET | `/api/v1/lab/order/{labOrderId}` | Staff JWT | get By Order Lab Report. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | GET | `/api/v1/lab/order/{labOrderId}` | Staff JWT | list By Order Lab Result. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | GET | `/api/v1/lab/order/{labOrderId}` | Staff JWT | list By Order Lab Sample. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | POST | `/api/v1/lab/order/{labOrderId}` | Staff JWT | collect Lab Sample. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | POST | `/api/v1/lab/order/{labOrderId}/generate` | Staff JWT | generate Lab Report. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | GET | `/api/v1/lab/orders` | Staff JWT | list Lab Order. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | POST | `/api/v1/lab/orders` | Staff JWT | create Lab Order. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | GET | `/api/v1/lab/orders/{id}` | Staff JWT | get Lab Order. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | POST | `/api/v1/lab/orders/{id}/cancel` | Staff JWT | cancel Lab Order. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | PUT | `/api/v1/lab/orders/{id}/status` | Staff JWT | update Status Lab Order. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | GET | `/api/v1/lab/orders/{labOrderId}/report` | Staff JWT | get By Order Lab Report. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | POST | `/api/v1/lab/orders/{labOrderId}/report/generate` | Staff JWT | generate Lab Report. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | GET | `/api/v1/lab/orders/{labOrderId}/results` | Staff JWT | list By Order Lab Result. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | POST | `/api/v1/lab/orders/{labOrderId}/samples` | Staff JWT | collect Lab Sample. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | POST | `/api/v1/lab/reports/{reportId}/amend` | Staff JWT | amend Report Lab Report. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | POST | `/api/v1/lab/reports/{reportId}/finalize` | Staff JWT | finalize Report Lab Report. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | POST | `/api/v1/lab/results/{id}/amend` | Staff JWT | amend Lab Result. Service authorization checks include LAB_RESULT_AMEND. Checks may depend on request data and tenant scope. |
| Laboratory | PUT | `/api/v1/lab/results/{id}/amend` | Staff JWT | amend Lab Result. Service authorization checks include LAB_RESULT_AMEND. Checks may depend on request data and tenant scope. |
| Laboratory | POST | `/api/v1/lab/results/{id}/finalize` | Staff JWT | finalize Lab Result. Service authorization checks include LAB_RESULT_FINALIZE. Checks may depend on request data and tenant scope. |
| Laboratory | PUT | `/api/v1/lab/results/{id}/finalize` | Staff JWT | finalize Lab Result. Service authorization checks include LAB_RESULT_FINALIZE. Checks may depend on request data and tenant scope. |
| Laboratory | POST | `/api/v1/lab/results/{id}/verify` | Staff JWT | verify Lab Result. Service authorization checks include LAB_RESULT_VERIFY. Checks may depend on request data and tenant scope. |
| Laboratory | PUT | `/api/v1/lab/results/{id}/verify` | Staff JWT | verify Lab Result. Service authorization checks include LAB_RESULT_VERIFY. Checks may depend on request data and tenant scope. |
| Laboratory | PUT | `/api/v1/lab/results/{resultId}` | Staff JWT | update Lab Result. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | GET | `/api/v1/lab/samples` | Staff JWT | list Lab Sample. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | POST | `/api/v1/lab/samples/{id}/receive` | Staff JWT | receive Lab Sample. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | PUT | `/api/v1/lab/samples/{id}/receive` | Staff JWT | receive Lab Sample. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | POST | `/api/v1/lab/samples/{id}/reject` | Staff JWT | reject Lab Sample. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | PUT | `/api/v1/lab/samples/{id}/reject` | Staff JWT | reject Lab Sample. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | POST | `/api/v1/lab/samples/{sampleId}/collect` | Staff JWT | mark Collected Lab Sample. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | GET | `/api/v1/lab/tests` | Staff JWT | list Lab Test Master. Service authorization checks include DOCTOR, HOSPITAL_ADMIN, HOSPITAL_OWNER, LAB_STAFF, LAB_TECHNICIAN, RECEPTIONIST. Checks may depend on request data and tenant scope. |
| Laboratory | POST | `/api/v1/lab/tests` | Staff JWT | create Lab Test Master. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope. |
| Laboratory | DELETE | `/api/v1/lab/tests/{id}` | Staff JWT | delete Lab Test Master. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope. |
| Laboratory | GET | `/api/v1/lab/tests/{id}` | Staff JWT | get Lab Test Master. Service authorization checks include DOCTOR, HOSPITAL_ADMIN, HOSPITAL_OWNER, LAB_STAFF, LAB_TECHNICIAN, RECEPTIONIST. Checks may depend on request data and tenant scope. |
| Laboratory | PUT | `/api/v1/lab/tests/{id}` | Staff JWT | update Lab Test Master. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope. |
| Laboratory | PATCH | `/api/v1/lab/tests/{id}/status` | Staff JWT | update Status Lab Test Master. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope. |
| Laboratory | GET | `/api/v1/sample-types` | Staff JWT | list Sample Type. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | POST | `/api/v1/sample-types` | Staff JWT | create Sample Type. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope. |
| Laboratory | DELETE | `/api/v1/sample-types/{id}` | Staff JWT | delete Sample Type. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope. |
| Laboratory | GET | `/api/v1/sample-types/{id}` | Staff JWT | get Sample Type. Subject to service authorization, tenant scope and subscription feature checks. |
| Laboratory | PUT | `/api/v1/sample-types/{id}` | Staff JWT | update Sample Type. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope. |

### Master Data

| Module | Method | Endpoint | Authentication | Description |
|---|---|---|---|---|
| Master Data | GET | `/api/v1/blood-group-masters` | Staff JWT | list Blood Group Master. Subject to service authorization, tenant scope and subscription feature checks. |
| Master Data | POST | `/api/v1/blood-group-masters` | Staff JWT | create Blood Group Master. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| Master Data | GET | `/api/v1/blood-group-masters/{id}` | Staff JWT | get Blood Group Master. Subject to service authorization, tenant scope and subscription feature checks. |
| Master Data | PUT | `/api/v1/blood-group-masters/{id}` | Staff JWT | update Blood Group Master. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| Master Data | GET | `/api/v1/departments` | Staff JWT | list Department. Subject to service authorization, tenant scope and subscription feature checks. |
| Master Data | POST | `/api/v1/departments` | Staff JWT | create Department. Subject to service authorization, tenant scope and subscription feature checks. |
| Master Data | DELETE | `/api/v1/departments/{id}` | Staff JWT | delete Department. Subject to service authorization, tenant scope and subscription feature checks. |
| Master Data | GET | `/api/v1/departments/{id}` | Staff JWT | get Department. Subject to service authorization, tenant scope and subscription feature checks. |
| Master Data | PUT | `/api/v1/departments/{id}` | Staff JWT | update Department. Subject to service authorization, tenant scope and subscription feature checks. |
| Master Data | PATCH | `/api/v1/departments/{id}/status` | Staff JWT | change Status Department. Subject to service authorization, tenant scope and subscription feature checks. |
| Master Data | GET | `/api/v1/gender-masters` | Staff JWT | list Gender Master. Subject to service authorization, tenant scope and subscription feature checks. |
| Master Data | POST | `/api/v1/gender-masters` | Staff JWT | create Gender Master. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| Master Data | GET | `/api/v1/gender-masters/{id}` | Staff JWT | get Gender Master. Subject to service authorization, tenant scope and subscription feature checks. |
| Master Data | PUT | `/api/v1/gender-masters/{id}` | Staff JWT | update Gender Master. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| Master Data | GET | `/api/v1/service-masters` | Staff JWT | list Service Master. Subject to service authorization, tenant scope and subscription feature checks. |
| Master Data | POST | `/api/v1/service-masters` | Staff JWT | create Service Master. Subject to service authorization, tenant scope and subscription feature checks. |
| Master Data | GET | `/api/v1/service-masters/{id}` | Staff JWT | get Service Master. Subject to service authorization, tenant scope and subscription feature checks. |
| Master Data | PUT | `/api/v1/service-masters/{id}` | Staff JWT | update Service Master. Subject to service authorization, tenant scope and subscription feature checks. |

### Notifications

| Module | Method | Endpoint | Authentication | Description |
|---|---|---|---|---|
| Notifications | GET | `/api/v1/notification-logs` | Staff JWT | list Logs Notification. Service authorization checks include NOTIFICATION_VIEW. Checks may depend on request data and tenant scope. |
| Notifications | GET | `/api/v1/notification-templates` | Staff JWT | list Templates Notification. Service authorization checks include NOTIFICATION_VIEW. Checks may depend on request data and tenant scope. |
| Notifications | POST | `/api/v1/notification-templates` | Staff JWT | create Template Notification. Service authorization checks include NOTIFICATION_SEND. Checks may depend on request data and tenant scope. |
| Notifications | PUT | `/api/v1/notification-templates/{templateId}` | Staff JWT | update Template Notification. Service authorization checks include NOTIFICATION_SEND. Checks may depend on request data and tenant scope. |
| Notifications | GET | `/api/v1/notifications` | Staff JWT | list Notification. Subject to service authorization, tenant scope and subscription feature checks. |
| Notifications | POST | `/api/v1/notifications` | Staff JWT | create Notification. Service authorization checks include NOTIFICATION_SEND. Checks may depend on request data and tenant scope. |
| Notifications | GET | `/api/v1/notifications/{id}` | Staff JWT | get Notification. Subject to service authorization, tenant scope and subscription feature checks. |
| Notifications | PATCH | `/api/v1/notifications/{id}/cancel` | Staff JWT | cancel Notification. Service authorization checks include NOTIFICATION_SEND. Checks may depend on request data and tenant scope. |
| Notifications | POST | `/api/v1/notifications/{id}/clear` | Staff JWT | clear One Notification. Subject to service authorization, tenant scope and subscription feature checks. |
| Notifications | POST | `/api/v1/notifications/{id}/dispatch` | Staff JWT | dispatch Notification. Service authorization checks include NOTIFICATION_SEND. Checks may depend on request data and tenant scope. |
| Notifications | POST | `/api/v1/notifications/{id}/read` | Staff JWT | mark Read Notification. Subject to service authorization, tenant scope and subscription feature checks. |
| Notifications | POST | `/api/v1/notifications/clear-all` | Staff JWT | clear All Notification. Subject to service authorization, tenant scope and subscription feature checks. |
| Notifications | POST | `/api/v1/notifications/read-all` | Staff JWT | mark All Read Notification. Subject to service authorization, tenant scope and subscription feature checks. |
| Notifications | GET | `/api/v1/notifications/unread-count` | Staff JWT | unread Count Notification. Subject to service authorization, tenant scope and subscription feature checks. |

### onboarding

| Module | Method | Endpoint | Authentication | Description |
|---|---|---|---|---|
| onboarding | GET | `/api/v1/owner/onboarding` | Staff JWT | list Branch Onboarding. Service authorization checks include HOSPITAL_OWNER. Checks may depend on request data and tenant scope. |
| onboarding | POST | `/api/v1/owner/onboarding` | Staff JWT | create Branch Onboarding. Service authorization checks include HOSPITAL_OWNER. Checks may depend on request data and tenant scope. |
| onboarding | GET | `/api/v1/owner/onboarding/{id}` | Staff JWT | get Branch Onboarding. Service authorization checks include HOSPITAL_OWNER. Checks may depend on request data and tenant scope. |
| onboarding | POST | `/api/v1/owner/onboarding/{id}/activate` | Staff JWT | activate Branch Onboarding. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| onboarding | POST | `/api/v1/owner/onboarding/{id}/approve` | Staff JWT | approve Branch Onboarding. Subject to service authorization, tenant scope and subscription feature checks. |
| onboarding | POST | `/api/v1/owner/onboarding/{id}/cancel` | Staff JWT | cancel Branch Onboarding. Service authorization checks include HOSPITAL_OWNER. Checks may depend on request data and tenant scope. |
| onboarding | POST | `/api/v1/owner/onboarding/{id}/complete-visit` | Staff JWT | complete Visit Branch Onboarding. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| onboarding | GET | `/api/v1/owner/onboarding/{id}/invitation` | Staff JWT | get Invitation Status Branch Onboarding. Service authorization checks include HOSPITAL_OWNER. Checks may depend on request data and tenant scope. |
| onboarding | POST | `/api/v1/owner/onboarding/{id}/invitation` | Staff JWT | send Invitation Branch Onboarding. Service authorization checks include HOSPITAL_OWNER, SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| onboarding | POST | `/api/v1/owner/onboarding/{id}/payment` | Staff JWT | initiate Payment Branch Onboarding. Service authorization checks include HOSPITAL_OWNER. Checks may depend on request data and tenant scope. |
| onboarding | POST | `/api/v1/owner/onboarding/{id}/plan-recommendation/confirm` | Staff JWT | confirm Plan Recommendation Branch Onboarding. Service authorization checks include HOSPITAL_OWNER. Checks may depend on request data and tenant scope. |
| onboarding | POST | `/api/v1/owner/onboarding/{id}/reject` | Staff JWT | reject Branch Onboarding. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| onboarding | POST | `/api/v1/owner/onboarding/{id}/schedule-visit` | Staff JWT | schedule Visit Branch Onboarding. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| onboarding | POST | `/api/v1/owner/onboarding/{id}/submit-payment` | Staff JWT | submit Payment Branch Onboarding. Service authorization checks include HOSPITAL_OWNER. Checks may depend on request data and tenant scope. |
| onboarding | GET | `/api/v1/owner/onboarding/management` | Staff JWT | management List Branch Onboarding. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| onboarding | GET | `/api/v1/owner/onboarding/management/{id}` | Staff JWT | management Get Branch Onboarding. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| onboarding | POST | `/api/v1/owner/onboarding/management/{id}/client-interest` | Staff JWT | client Interest Branch Onboarding. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| onboarding | GET | `/api/v1/owner/onboarding/management/{id}/recommended-plans` | Staff JWT | recommended Plans Branch Onboarding. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| onboarding | POST | `/api/v1/owner/onboarding/management/{id}/verify-payment` | Staff JWT | verify Payment Branch Onboarding. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| onboarding | GET | `/api/v1/owner/onboarding/review-queue` | Staff JWT | review Queue Branch Onboarding. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |

### Organizations

| Module | Method | Endpoint | Authentication | Description |
|---|---|---|---|---|
| Organizations | GET | `/api/v1/holidays` | Staff JWT | list Holiday. Service authorization checks include ORGANIZATION_VIEW. Checks may depend on request data and tenant scope. |
| Organizations | POST | `/api/v1/holidays` | Staff JWT | create Holiday. Service authorization checks include ORGANIZATION_UPDATE. Checks may depend on request data and tenant scope. |
| Organizations | DELETE | `/api/v1/holidays/{id}` | Staff JWT | delete Holiday. Service authorization checks include ORGANIZATION_UPDATE. Checks may depend on request data and tenant scope. |
| Organizations | GET | `/api/v1/holidays/{id}` | Staff JWT | get Holiday. Service authorization checks include ORGANIZATION_VIEW. Checks may depend on request data and tenant scope. |
| Organizations | PUT | `/api/v1/holidays/{id}` | Staff JWT | update Holiday. Service authorization checks include ORGANIZATION_UPDATE. Checks may depend on request data and tenant scope. |
| Organizations | GET | `/api/v1/organizations` | Staff JWT | list Organization. Service authorization checks include ORGANIZATION_VIEW. Checks may depend on request data and tenant scope. |
| Organizations | POST | `/api/v1/organizations` | Staff JWT | create Organization. Service authorization checks include ORGANIZATION_CREATE. Checks may depend on request data and tenant scope. |
| Organizations | DELETE | `/api/v1/organizations/{id}` | Staff JWT | delete Organization. Service authorization checks include ORGANIZATION_DELETE, SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| Organizations | GET | `/api/v1/organizations/{id}` | Staff JWT | get Organization. Service authorization checks include ORGANIZATION_VIEW. Checks may depend on request data and tenant scope. |
| Organizations | PUT | `/api/v1/organizations/{id}` | Staff JWT | update Organization. Service authorization checks include ORGANIZATION_UPDATE. Checks may depend on request data and tenant scope. |
| Organizations | PATCH | `/api/v1/organizations/{id}/status` | Staff JWT | change Status Organization. Service authorization checks include ORGANIZATION_UPDATE. Checks may depend on request data and tenant scope. |
| Organizations | GET | `/api/v1/organizations/{organizationId}/settings` | Staff JWT | get Hospital Setting. Service authorization checks include ORGANIZATION_VIEW. Checks may depend on request data and tenant scope. |
| Organizations | PUT | `/api/v1/organizations/{organizationId}/settings` | Staff JWT | update Hospital Setting. Service authorization checks include ORGANIZATION_UPDATE. Checks may depend on request data and tenant scope. |

### Outpatient Care

| Module | Method | Endpoint | Authentication | Description |
|---|---|---|---|---|
| Outpatient Care | GET | `/api/v1/opd-visits` | Staff JWT | list Opd Visit. Service authorization checks include OPD_VIEW. Checks may depend on request data and tenant scope. |
| Outpatient Care | POST | `/api/v1/opd-visits` | Staff JWT | create Opd Visit. Service authorization checks include OPD_CREATE. Checks may depend on request data and tenant scope. |
| Outpatient Care | GET | `/api/v1/opd-visits/{id}` | Staff JWT | get Opd Visit. Service authorization checks include OPD_VIEW. Checks may depend on request data and tenant scope. |
| Outpatient Care | PUT | `/api/v1/opd-visits/{id}` | Staff JWT | update Opd Visit. Service authorization checks include OPD_UPDATE. Checks may depend on request data and tenant scope. |
| Outpatient Care | POST | `/api/v1/opd-visits/{id}/status` | Staff JWT | update Status Opd Visit. Service authorization checks include COMPLETED. Checks may depend on request data and tenant scope. |
| Outpatient Care | GET | `/api/v1/opd/queue` | Staff JWT | get Queue Opd Queue. Service authorization checks include OPD_VIEW. Checks may depend on request data and tenant scope. |
| Outpatient Care | POST | `/api/v1/opd/queue/{visitId}/call` | Staff JWT | call Opd Queue. Service authorization checks include COMPLETED. Checks may depend on request data and tenant scope. |
| Outpatient Care | POST | `/api/v1/opd/queue/{visitId}/start` | Staff JWT | start Opd Queue. Service authorization checks include COMPLETED. Checks may depend on request data and tenant scope. |
| Outpatient Care | GET | `/api/v1/opd/visits` | Staff JWT | list Legacy Opd Visit. Service authorization checks include OPD_VIEW. Checks may depend on request data and tenant scope. |
| Outpatient Care | POST | `/api/v1/opd/visits` | Staff JWT | create Opd Visit. Service authorization checks include OPD_CREATE. Checks may depend on request data and tenant scope. |
| Outpatient Care | GET | `/api/v1/opd/visits/{id}` | Staff JWT | get Opd Visit. Service authorization checks include OPD_VIEW. Checks may depend on request data and tenant scope. |
| Outpatient Care | PUT | `/api/v1/opd/visits/{id}` | Staff JWT | update Opd Visit. Service authorization checks include OPD_UPDATE. Checks may depend on request data and tenant scope. |
| Outpatient Care | POST | `/api/v1/opd/visits/{id}/check-in` | Staff JWT | check In Opd Visit. Service authorization checks include COMPLETED. Checks may depend on request data and tenant scope. |
| Outpatient Care | POST | `/api/v1/opd/visits/{id}/complete` | Staff JWT | complete Opd Visit. Service authorization checks include COMPLETED. Checks may depend on request data and tenant scope. |
| Outpatient Care | GET | `/api/v1/visit-types` | Staff JWT | list Visit Type. Service authorization checks include OPD_VIEW. Checks may depend on request data and tenant scope. |
| Outpatient Care | POST | `/api/v1/visit-types` | Staff JWT | create Visit Type. Service authorization checks include VISIT_TYPE_MANAGE. Checks may depend on request data and tenant scope. |
| Outpatient Care | GET | `/api/v1/visit-types/{id}` | Staff JWT | get Visit Type. Service authorization checks include OPD_VIEW. Checks may depend on request data and tenant scope. |
| Outpatient Care | PUT | `/api/v1/visit-types/{id}` | Staff JWT | update Visit Type. Service authorization checks include VISIT_TYPE_MANAGE. Checks may depend on request data and tenant scope. |

### Patient Billing

| Module | Method | Endpoint | Authentication | Description |
|---|---|---|---|---|
| Patient Billing | GET | `/api/v1/patient-bills` | Staff JWT | list Patient Bill. Subject to service authorization, tenant scope and subscription feature checks. |
| Patient Billing | POST | `/api/v1/patient-bills` | Staff JWT | create Patient Bill. Service authorization checks include PATIENT_BILL_CREATE. Checks may depend on request data and tenant scope. |
| Patient Billing | POST | `/api/v1/patient-bills/{billId}/issue` | Staff JWT | issue Patient Bill. Service authorization checks include PATIENT_BILL_CREATE. Checks may depend on request data and tenant scope. |
| Patient Billing | POST | `/api/v1/patient-bills/{billId}/payments` | Staff JWT | create Patient Payment. Service authorization checks include PATIENT_PAYMENT_CREATE. Checks may depend on request data and tenant scope. |
| Patient Billing | GET | `/api/v1/patient-bills/{id}` | Staff JWT | get Patient Bill. Service authorization checks include PATIENT_BILL_VIEW. Checks may depend on request data and tenant scope. |
| Patient Billing | GET | `/api/v1/patient-charges` | Staff JWT | list Patient Charge. Subject to service authorization, tenant scope and subscription feature checks. |
| Patient Billing | POST | `/api/v1/patient-charges` | Staff JWT | create Patient Charge. Service authorization checks include PATIENT_CHARGE_CREATE. Checks may depend on request data and tenant scope. |
| Patient Billing | GET | `/api/v1/patient-charges/{id}` | Staff JWT | get Patient Charge. Subject to service authorization, tenant scope and subscription feature checks. |
| Patient Billing | GET | `/api/v1/patient-payments` | Staff JWT | list Patient Payment. Service authorization checks include PATIENT_PAYMENT_VIEW. Checks may depend on request data and tenant scope. |
| Patient Billing | GET | `/api/v1/patient-payments/{paymentId}` | Staff JWT | get Patient Payment. Service authorization checks include PATIENT_PAYMENT_VIEW. Checks may depend on request data and tenant scope. |
| Patient Billing | GET | `/api/v1/patient-payments/{paymentId}/transactions` | Staff JWT | list Transactions Patient Payment. Subject to service authorization, tenant scope and subscription feature checks. |
| Patient Billing | POST | `/api/v1/patient-payments/{paymentId}/transactions` | Staff JWT | create Transaction Patient Payment. Service authorization checks include PATIENT_PAYMENT_CREATE. Checks may depend on request data and tenant scope. |
| Patient Billing | GET | `/api/v1/patient-receipts` | Staff JWT | list Patient Receipt. Subject to service authorization, tenant scope and subscription feature checks. |
| Patient Billing | GET | `/api/v1/patient-receipts/{receiptId}` | Staff JWT | get Patient Receipt. Subject to service authorization, tenant scope and subscription feature checks. |
| Patient Billing | GET | `/api/v1/patient-receipts/{receiptId}/pdf` | Staff JWT | pdf Patient Receipt. Subject to service authorization, tenant scope and subscription feature checks. |
| Patient Billing | GET | `/api/v1/patient-refunds` | Staff JWT | list Patient Refund. Service authorization checks include PATIENT_REFUND_VIEW. Checks may depend on request data and tenant scope. |
| Patient Billing | POST | `/api/v1/patient-refunds` | Staff JWT | request Patient Refund. Service authorization checks include PATIENT_REFUND_REQUEST. Checks may depend on request data and tenant scope. |
| Patient Billing | GET | `/api/v1/patient-refunds/{refundId}` | Staff JWT | get Patient Refund. Service authorization checks include PATIENT_REFUND_VIEW. Checks may depend on request data and tenant scope. |
| Patient Billing | POST | `/api/v1/patient-refunds/{refundId}/approve` | Staff JWT | approve Patient Refund. Service authorization checks include PATIENT_REFUND_APPROVE. Checks may depend on request data and tenant scope. |
| Patient Billing | POST | `/api/v1/patient-refunds/{refundId}/process` | Staff JWT | process Patient Refund. Service authorization checks include PATIENT_REFUND_PROCESS. Checks may depend on request data and tenant scope. |
| Patient Billing | GET | `/api/v1/payment-methods` | Staff JWT | list Payment Method. Subject to service authorization, tenant scope and subscription feature checks. |
| Patient Billing | POST | `/api/v1/payment-methods` | Staff JWT | create Payment Method. Subject to service authorization, tenant scope and subscription feature checks. |
| Patient Billing | DELETE | `/api/v1/payment-methods/{id}` | Staff JWT | delete Payment Method. Subject to service authorization, tenant scope and subscription feature checks. |
| Patient Billing | GET | `/api/v1/payment-methods/{id}` | Staff JWT | get Payment Method. Subject to service authorization, tenant scope and subscription feature checks. |
| Patient Billing | PUT | `/api/v1/payment-methods/{id}` | Staff JWT | update Payment Method. Subject to service authorization, tenant scope and subscription feature checks. |
| Patient Billing | GET | `/api/v1/refund-methods` | Staff JWT | list Refund Method. Subject to service authorization, tenant scope and subscription feature checks. |
| Patient Billing | POST | `/api/v1/refund-methods` | Staff JWT | create Refund Method. Subject to service authorization, tenant scope and subscription feature checks. |
| Patient Billing | DELETE | `/api/v1/refund-methods/{id}` | Staff JWT | delete Refund Method. Subject to service authorization, tenant scope and subscription feature checks. |
| Patient Billing | GET | `/api/v1/refund-methods/{id}` | Staff JWT | get Refund Method. Subject to service authorization, tenant scope and subscription feature checks. |
| Patient Billing | PUT | `/api/v1/refund-methods/{id}` | Staff JWT | update Refund Method. Subject to service authorization, tenant scope and subscription feature checks. |
| Patient Billing | POST | `/api/v1/webhooks/payments/patient` | Signed HMAC callback | process Payment Patient Payment Webhook. Signed callback: HMAC-SHA256 over timestamp + dot + exact JSON bytes; timestamp must be within 300 seconds. |

### Patient Portal

| Module | Method | Endpoint | Authentication | Description |
|---|---|---|---|---|
| Patient Portal | GET | `/api/v1/portal/appointments` | Portal bearer session | appointments Patient Portal. Uses an opaque patient portal session token, not a staff JWT. |
| Patient Portal | POST | `/api/v1/portal/auth/login` | Public | login Patient Portal. |
| Patient Portal | POST | `/api/v1/portal/auth/logout` | Portal bearer session | logout Patient Portal. Uses an opaque patient portal session token, not a staff JWT. |
| Patient Portal | GET | `/api/v1/portal/bills` | Portal bearer session | bills Patient Portal. Uses an opaque patient portal session token, not a staff JWT. |
| Patient Portal | GET | `/api/v1/portal/dicom` | Portal bearer session | list Portal Resource. Uses an opaque patient portal session token, not a staff JWT. |
| Patient Portal | GET | `/api/v1/portal/discharges` | Portal bearer session | list Portal Resource. Uses an opaque patient portal session token, not a staff JWT. |
| Patient Portal | GET | `/api/v1/portal/documents` | Portal bearer session | documents Patient Portal. Uses an opaque patient portal session token, not a staff JWT. |
| Patient Portal | GET | `/api/v1/portal/lab-orders` | Portal bearer session | lab Orders Patient Portal. Uses an opaque patient portal session token, not a staff JWT. |
| Patient Portal | GET | `/api/v1/portal/lab-reports` | Portal bearer session | list Portal Resource. Uses an opaque patient portal session token, not a staff JWT. |
| Patient Portal | GET | `/api/v1/portal/me` | Portal bearer session | profile Patient Portal. Uses an opaque patient portal session token, not a staff JWT. |
| Patient Portal | GET | `/api/v1/portal/notifications` | Portal bearer session | list Portal Resource. Uses an opaque patient portal session token, not a staff JWT. |
| Patient Portal | GET | `/api/v1/portal/payments` | Portal bearer session | list Portal Resource. Uses an opaque patient portal session token, not a staff JWT. |
| Patient Portal | GET | `/api/v1/portal/prescriptions` | Portal bearer session | prescriptions Patient Portal. Uses an opaque patient portal session token, not a staff JWT. |
| Patient Portal | GET | `/api/v1/portal/radiology-reports` | Portal bearer session | list Portal Resource. Uses an opaque patient portal session token, not a staff JWT. |
| Patient Portal | GET | `/api/v1/portal/receipts` | Portal bearer session | list Portal Resource. Uses an opaque patient portal session token, not a staff JWT. |
| Patient Portal | GET | `/api/v1/portal/visits` | Portal bearer session | visits Patient Portal. Uses an opaque patient portal session token, not a staff JWT. |

### Patients

| Module | Method | Endpoint | Authentication | Description |
|---|---|---|---|---|
| Patients | GET | `/api/v1/patients` | Staff JWT | list Patient. Subject to service authorization, tenant scope and subscription feature checks. |
| Patients | POST | `/api/v1/patients` | Staff JWT | create Patient. Subject to service authorization, tenant scope and subscription feature checks. |
| Patients | GET | `/api/v1/patients/{patientId}` | Staff JWT | get Patient. Subject to service authorization, tenant scope and subscription feature checks. |
| Patients | PUT | `/api/v1/patients/{patientId}` | Staff JWT | update Patient. Subject to service authorization, tenant scope and subscription feature checks. |
| Patients | PATCH | `/api/v1/patients/{patientId}/archive` | Staff JWT | archive Patient. Subject to service authorization, tenant scope and subscription feature checks. |
| Patients | GET | `/api/v1/patients/{patientId}/consents` | Staff JWT | list Patient Consent. Subject to service authorization, tenant scope and subscription feature checks. |
| Patients | POST | `/api/v1/patients/{patientId}/consents` | Staff JWT | create Patient Consent. Subject to service authorization, tenant scope and subscription feature checks. |
| Patients | POST | `/api/v1/patients/{patientId}/consents/{consentId}/revoke` | Staff JWT | revoke Patient Consent. Subject to service authorization, tenant scope and subscription feature checks. |
| Patients | GET | `/api/v1/patients/{patientId}/contacts` | Staff JWT | list Patient Contact. Subject to service authorization, tenant scope and subscription feature checks. |
| Patients | POST | `/api/v1/patients/{patientId}/contacts` | Staff JWT | create Patient Contact. Subject to service authorization, tenant scope and subscription feature checks. |
| Patients | DELETE | `/api/v1/patients/{patientId}/contacts/{contactId}` | Staff JWT | delete Patient Contact. Subject to service authorization, tenant scope and subscription feature checks. |
| Patients | PUT | `/api/v1/patients/{patientId}/contacts/{contactId}` | Staff JWT | update Patient Contact. Subject to service authorization, tenant scope and subscription feature checks. |
| Patients | GET | `/api/v1/patients/{patientId}/family-relationships` | Staff JWT | list Patient Family Relationship. Subject to service authorization, tenant scope and subscription feature checks. |
| Patients | POST | `/api/v1/patients/{patientId}/family-relationships` | Staff JWT | create Patient Family Relationship. Subject to service authorization, tenant scope and subscription feature checks. |
| Patients | DELETE | `/api/v1/patients/{patientId}/family-relationships/{relationshipId}` | Staff JWT | remove Patient Family Relationship. Subject to service authorization, tenant scope and subscription feature checks. |
| Patients | GET | `/api/v1/patients/{patientId}/identifiers` | Staff JWT | list Patient Identifier. Subject to service authorization, tenant scope and subscription feature checks. |
| Patients | POST | `/api/v1/patients/{patientId}/identifiers` | Staff JWT | create Patient Identifier. Subject to service authorization, tenant scope and subscription feature checks. |
| Patients | DELETE | `/api/v1/patients/{patientId}/identifiers/{identifierId}` | Staff JWT | delete Patient Identifier. Subject to service authorization, tenant scope and subscription feature checks. |
| Patients | GET | `/api/v1/patients/{patientId}/vitals` | Staff JWT | list Patient Vital. Subject to service authorization, tenant scope and subscription feature checks. |
| Patients | POST | `/api/v1/patients/{patientId}/vitals` | Staff JWT | record Patient Vital. Subject to service authorization, tenant scope and subscription feature checks. |
| Patients | POST | `/api/v1/receptionist/patient-registration` | Staff JWT | register Receptionist Patient Registration. Service authorization checks include RECEP_PATIENT_CREATE. Checks may depend on request data and tenant scope. |

### pricing

| Module | Method | Endpoint | Authentication | Description |
|---|---|---|---|---|
| pricing | GET | `/api/v1/laboratory/pricing` | Staff JWT | catalog Laboratory Pricing. Subject to service authorization, tenant scope and subscription feature checks. |
| pricing | GET | `/api/v1/laboratory/pricing/effective/{testId}` | Staff JWT | effective Laboratory Pricing. Service authorization checks include DOCTOR, HOSPITAL_ADMIN, HOSPITAL_OWNER, LAB_STAFF, LAB_TECHNICIAN, RECEPTIONIST. Checks may depend on request data and tenant scope. |
| pricing | GET | `/api/v1/laboratory/pricing/history/{testId}` | Staff JWT | history Laboratory Pricing. Subject to service authorization, tenant scope and subscription feature checks. |
| pricing | POST | `/api/v1/laboratory/pricing/operations/{id}/publish` | Staff JWT | publish Laboratory Pricing. Subject to service authorization, tenant scope and subscription feature checks. |
| pricing | POST | `/api/v1/laboratory/pricing/preview` | Staff JWT | preview Laboratory Pricing. Subject to service authorization, tenant scope and subscription feature checks. |
| pricing | GET | `/api/v1/owner/doctor-fees` | Staff JWT | catalog Doctor Consultation Pricing. Subject to service authorization, tenant scope and subscription feature checks. |
| pricing | GET | `/api/v1/owner/doctor-fees/analytics` | Staff JWT | analytics Doctor Consultation Pricing. Service authorization checks include HOSPITAL_OWNER. Checks may depend on request data and tenant scope. |
| pricing | POST | `/api/v1/owner/doctor-fees/bulk-initial/preview` | Staff JWT | preview Doctor Consultation Pricing. Subject to service authorization, tenant scope and subscription feature checks. |
| pricing | POST | `/api/v1/owner/doctor-fees/bulk-initial/publish` | Staff JWT | publish Doctor Consultation Pricing. Subject to service authorization, tenant scope and subscription feature checks. |
| pricing | POST | `/api/v1/owner/doctor-fees/bulk-revision/preview` | Staff JWT | revision Doctor Consultation Pricing. Subject to service authorization, tenant scope and subscription feature checks. |
| pricing | POST | `/api/v1/owner/doctor-fees/bulk-revision/publish` | Staff JWT | publish Doctor Consultation Pricing. Subject to service authorization, tenant scope and subscription feature checks. |
| pricing | GET | `/api/v1/owner/doctor-fees/export` | Staff JWT | export Doctor Consultation Pricing. Service authorization checks include HOSPITAL_OWNER. Checks may depend on request data and tenant scope. |
| pricing | GET | `/api/v1/owner/doctor-fees/history` | Staff JWT | history Doctor Consultation Pricing. Subject to service authorization, tenant scope and subscription feature checks. |
| pricing | GET | `/api/v1/owner/doctor-fees/import-template` | Staff JWT | template Doctor Consultation Pricing. Service authorization checks include HOSPITAL_OWNER. Checks may depend on request data and tenant scope. |
| pricing | POST | `/api/v1/owner/doctor-fees/import/publish` | Staff JWT | publish Doctor Consultation Pricing. Subject to service authorization, tenant scope and subscription feature checks. |
| pricing | POST | `/api/v1/owner/doctor-fees/import/validate` | Staff JWT | upload Doctor Consultation Pricing. Service authorization checks include HOSPITAL_OWNER. Checks may depend on request data and tenant scope. |
| pricing | POST | `/api/v1/owner/doctor-fees/initial/preview` | Staff JWT | preview Doctor Consultation Pricing. Subject to service authorization, tenant scope and subscription feature checks. |
| pricing | GET | `/api/v1/owner/doctor-fees/overview` | Staff JWT | catalog Doctor Consultation Pricing. Subject to service authorization, tenant scope and subscription feature checks. |
| pricing | GET | `/api/v1/owner/doctor-fees/pending` | Staff JWT | catalog Doctor Consultation Pricing. Subject to service authorization, tenant scope and subscription feature checks. |
| pricing | POST | `/api/v1/owner/doctor-fees/preview` | Staff JWT | preview Doctor Consultation Pricing. Subject to service authorization, tenant scope and subscription feature checks. |
| pricing | POST | `/api/v1/owner/doctor-fees/publish` | Staff JWT | publish Doctor Consultation Pricing. Subject to service authorization, tenant scope and subscription feature checks. |
| pricing | POST | `/api/v1/owner/doctor-fees/revisions/preview` | Staff JWT | preview Doctor Consultation Pricing. Subject to service authorization, tenant scope and subscription feature checks. |
| pricing | GET | `/api/v1/owner/doctor-fees/upcoming` | Staff JWT | history Doctor Consultation Pricing. Subject to service authorization, tenant scope and subscription feature checks. |
| pricing | GET | `/api/v1/owner/pricing/catalog` | Staff JWT | catalog Owner Pricing. Subject to service authorization, tenant scope and subscription feature checks. |
| pricing | GET | `/api/v1/owner/pricing/versions` | Staff JWT | versions Owner Pricing. Subject to service authorization, tenant scope and subscription feature checks. |
| pricing | POST | `/api/v1/owner/pricing/versions` | Staff JWT | create Owner Pricing. Subject to service authorization, tenant scope and subscription feature checks. |
| pricing | POST | `/api/v1/owner/pricing/versions/{versionId}/cancel` | Staff JWT | cancel Owner Pricing. Subject to service authorization, tenant scope and subscription feature checks. |
| pricing | GET | `/api/v1/owner/pricing/versions/{versionId}/impact` | Staff JWT | impact Owner Pricing. Subject to service authorization, tenant scope and subscription feature checks. |
| pricing | POST | `/api/v1/owner/pricing/versions/bulk` | Staff JWT | create Bulk Owner Pricing. Subject to service authorization, tenant scope and subscription feature checks. |

### Radiology

| Module | Method | Endpoint | Authentication | Description |
|---|---|---|---|---|
| Radiology | GET | `/api/v1/radiology/modalities` | Staff JWT | list Radiology Modality. Subject to service authorization, tenant scope and subscription feature checks. |
| Radiology | POST | `/api/v1/radiology/modalities` | Staff JWT | create Radiology Modality. Subject to service authorization, tenant scope and subscription feature checks. |
| Radiology | DELETE | `/api/v1/radiology/modalities/{id}` | Staff JWT | delete Radiology Modality. Subject to service authorization, tenant scope and subscription feature checks. |
| Radiology | GET | `/api/v1/radiology/modalities/{id}` | Staff JWT | get Radiology Modality. Subject to service authorization, tenant scope and subscription feature checks. |
| Radiology | PUT | `/api/v1/radiology/modalities/{id}` | Staff JWT | update Radiology Modality. Subject to service authorization, tenant scope and subscription feature checks. |
| Radiology | GET | `/api/v1/radiology/orders` | Staff JWT | list Radiology Order. Subject to service authorization, tenant scope and subscription feature checks. |
| Radiology | POST | `/api/v1/radiology/orders` | Staff JWT | create Radiology Order. Service authorization checks include RADIOLOGY_ORDER_CREATE. Checks may depend on request data and tenant scope. |
| Radiology | GET | `/api/v1/radiology/orders/{id}` | Staff JWT | get Radiology Order. Subject to service authorization, tenant scope and subscription feature checks. |
| Radiology | POST | `/api/v1/radiology/orders/{orderId}/schedule` | Staff JWT | schedule Radiology Order. Subject to service authorization, tenant scope and subscription feature checks. |
| Radiology | GET | `/api/v1/radiology/procedure-categories` | Staff JWT | list Radiology Procedure Category. Subject to service authorization, tenant scope and subscription feature checks. |
| Radiology | POST | `/api/v1/radiology/procedure-categories` | Staff JWT | create Radiology Procedure Category. Subject to service authorization, tenant scope and subscription feature checks. |
| Radiology | DELETE | `/api/v1/radiology/procedure-categories/{id}` | Staff JWT | delete Radiology Procedure Category. Subject to service authorization, tenant scope and subscription feature checks. |
| Radiology | GET | `/api/v1/radiology/procedure-categories/{id}` | Staff JWT | get Radiology Procedure Category. Subject to service authorization, tenant scope and subscription feature checks. |
| Radiology | PUT | `/api/v1/radiology/procedure-categories/{id}` | Staff JWT | update Radiology Procedure Category. Subject to service authorization, tenant scope and subscription feature checks. |
| Radiology | GET | `/api/v1/radiology/procedures` | Staff JWT | list Radiology Procedure. Subject to service authorization, tenant scope and subscription feature checks. |
| Radiology | POST | `/api/v1/radiology/procedures` | Staff JWT | create Radiology Procedure. Subject to service authorization, tenant scope and subscription feature checks. |
| Radiology | DELETE | `/api/v1/radiology/procedures/{id}` | Staff JWT | delete Radiology Procedure. Subject to service authorization, tenant scope and subscription feature checks. |
| Radiology | GET | `/api/v1/radiology/procedures/{id}` | Staff JWT | get Radiology Procedure. Subject to service authorization, tenant scope and subscription feature checks. |
| Radiology | PUT | `/api/v1/radiology/procedures/{id}` | Staff JWT | update Radiology Procedure. Subject to service authorization, tenant scope and subscription feature checks. |
| Radiology | PATCH | `/api/v1/radiology/procedures/{id}/status` | Staff JWT | set Status Radiology Procedure. Subject to service authorization, tenant scope and subscription feature checks. |
| Radiology | PUT | `/api/v1/radiology/reports/{reportId}` | Staff JWT | update Radiology Report. Subject to service authorization, tenant scope and subscription feature checks. |
| Radiology | POST | `/api/v1/radiology/reports/{reportId}/amend` | Staff JWT | amend Radiology Report. Service authorization checks include RADIOLOGY_REPORT_AMEND. Checks may depend on request data and tenant scope. |
| Radiology | POST | `/api/v1/radiology/reports/{reportId}/finalize` | Staff JWT | finalize Radiology Report. Service authorization checks include RADIOLOGY_REPORT_FINALIZE. Checks may depend on request data and tenant scope. |
| Radiology | GET | `/api/v1/radiology/studies` | Staff JWT | list Radiology Study. Subject to service authorization, tenant scope and subscription feature checks. |
| Radiology | GET | `/api/v1/radiology/studies/{studyId}` | Staff JWT | get Radiology Study. Subject to service authorization, tenant scope and subscription feature checks. |
| Radiology | POST | `/api/v1/radiology/studies/{studyId}/complete` | Staff JWT | complete Radiology Study. Subject to service authorization, tenant scope and subscription feature checks. |
| Radiology | GET | `/api/v1/radiology/studies/{studyId}/report` | Staff JWT | get Report Radiology Study. Subject to service authorization, tenant scope and subscription feature checks. |
| Radiology | POST | `/api/v1/radiology/studies/{studyId}/report` | Staff JWT | create Report Radiology Study. Subject to service authorization, tenant scope and subscription feature checks. |
| Radiology | POST | `/api/v1/radiology/studies/{studyId}/start` | Staff JWT | start Radiology Study. Subject to service authorization, tenant scope and subscription feature checks. |

### receptionist

| Module | Method | Endpoint | Authentication | Description |
|---|---|---|---|---|
| receptionist | GET | `/api/v1/admission-requests` | Staff JWT | list Admission Request. Service authorization checks include RECEP_ADMISSION_VIEW. Checks may depend on request data and tenant scope. |
| receptionist | POST | `/api/v1/admission-requests` | Staff JWT | create Admission Request. Service authorization checks include RECEP_ADMISSION_CREATE. Checks may depend on request data and tenant scope. |
| receptionist | GET | `/api/v1/admission-requests/{id}` | Staff JWT | get Admission Request. Service authorization checks include RECEP_ADMISSION_VIEW. Checks may depend on request data and tenant scope. |
| receptionist | PUT | `/api/v1/admission-requests/{id}` | Staff JWT | update Admission Request. Service authorization checks include RECEP_ADMISSION_VIEW. Checks may depend on request data and tenant scope. |
| receptionist | GET | `/api/v1/admission-requests/{id}/admission-slip` | Staff JWT | admission Slip Admission Request. Service authorization checks include RECEP_ADMISSION_VIEW. Checks may depend on request data and tenant scope. |
| receptionist | POST | `/api/v1/admission-requests/{id}/approve` | Staff JWT | approve Admission Request. Service authorization checks include IPD_ADMISSION_UPDATE. Checks may depend on request data and tenant scope. |
| receptionist | POST | `/api/v1/admission-requests/{id}/cancel` | Staff JWT | cancel Admission Request. Service authorization checks include RECEP_ADMISSION_CREATE. Checks may depend on request data and tenant scope. |
| receptionist | POST | `/api/v1/admission-requests/{id}/finalize` | Staff JWT | finalize Admission Admission Request. Subject to service authorization, tenant scope and subscription feature checks. |
| receptionist | POST | `/api/v1/admission-requests/{id}/reject` | Staff JWT | reject Admission Request. Service authorization checks include IPD_ADMISSION_UPDATE. Checks may depend on request data and tenant scope. |
| receptionist | POST | `/api/v1/admission-requests/{id}/submit` | Staff JWT | submit Admission Request. Service authorization checks include RECEP_ADMISSION_CREATE. Checks may depend on request data and tenant scope. |
| receptionist | GET | `/api/v1/attendant-passes` | Staff JWT | list Attendant Pass. Service authorization checks include RECEP_ADMISSION_VIEW. Checks may depend on request data and tenant scope. |
| receptionist | POST | `/api/v1/attendant-passes` | Staff JWT | issue Attendant Pass. Service authorization checks include RECEP_ADMISSION_VIEW. Checks may depend on request data and tenant scope. |
| receptionist | GET | `/api/v1/attendant-passes/{id}` | Staff JWT | get Attendant Pass. Service authorization checks include RECEP_ADMISSION_VIEW. Checks may depend on request data and tenant scope. |
| receptionist | POST | `/api/v1/attendant-passes/{id}/revoke` | Staff JWT | revoke Attendant Pass. Service authorization checks include RECEP_ADMISSION_VIEW. Checks may depend on request data and tenant scope. |
| receptionist | GET | `/api/v1/bed-transfer-requests` | Staff JWT | list Bed Transfer Request. Service authorization checks include RECEP_BED_VIEW. Checks may depend on request data and tenant scope. |
| receptionist | POST | `/api/v1/bed-transfer-requests` | Staff JWT | create Bed Transfer Request. Service authorization checks include RECEP_BED_VIEW. Checks may depend on request data and tenant scope. |
| receptionist | GET | `/api/v1/bed-transfer-requests/{id}` | Staff JWT | get Bed Transfer Request. Service authorization checks include RECEP_BED_VIEW. Checks may depend on request data and tenant scope. |
| receptionist | POST | `/api/v1/bed-transfer-requests/{id}/approve` | Staff JWT | approve Bed Transfer Request. Service authorization checks include IPD_BED_TRANSFER. Checks may depend on request data and tenant scope. |
| receptionist | POST | `/api/v1/bed-transfer-requests/{id}/reject` | Staff JWT | reject Bed Transfer Request. Service authorization checks include IPD_BED_TRANSFER. Checks may depend on request data and tenant scope. |
| receptionist | GET | `/api/v1/discharge-clearances/admission/{admissionId}` | Staff JWT | list For Admission Discharge Clearance. Service authorization checks include RECEP_DISCHARGE_VIEW. Checks may depend on request data and tenant scope. |
| receptionist | POST | `/api/v1/discharge-clearances/admission/{admissionId}/clear` | Staff JWT | clear Discharge Clearance. Subject to service authorization, tenant scope and subscription feature checks. |
| receptionist | GET | `/api/v1/discharge-clearances/admission/{admissionId}/complete` | Staff JWT | is Complete Discharge Clearance. Service authorization checks include RECEP_DISCHARGE_VIEW. Checks may depend on request data and tenant scope. |
| receptionist | GET | `/api/v1/discharge-clearances/admission/{admissionId}/pending` | Staff JWT | list Pending Discharge Clearance. Service authorization checks include RECEP_DISCHARGE_VIEW. Checks may depend on request data and tenant scope. |
| receptionist | GET | `/api/v1/doctor-advice/{id}` | Staff JWT | get Doctor Advice. Service authorization checks include RECEP_ADMISSION_VIEW. Checks may depend on request data and tenant scope. |
| receptionist | GET | `/api/v1/doctor-advice/patient/{patientId}` | Staff JWT | list For Patient Doctor Advice. Service authorization checks include RECEP_ADMISSION_VIEW. Checks may depend on request data and tenant scope. |
| receptionist | GET | `/api/v1/receptionist-tasks` | Staff JWT | list Receptionist Task. Service authorization checks include RECEP_TASK_VIEW. Checks may depend on request data and tenant scope. |
| receptionist | POST | `/api/v1/receptionist-tasks` | Staff JWT | create Receptionist Task. Service authorization checks include RECEP_TASK_VIEW. Checks may depend on request data and tenant scope. |
| receptionist | GET | `/api/v1/receptionist-tasks/{id}` | Staff JWT | get Receptionist Task. Service authorization checks include RECEP_TASK_VIEW. Checks may depend on request data and tenant scope. |
| receptionist | POST | `/api/v1/receptionist-tasks/{id}/cancel` | Staff JWT | cancel Receptionist Task. Service authorization checks include RECEP_TASK_VIEW. Checks may depend on request data and tenant scope. |
| receptionist | POST | `/api/v1/receptionist-tasks/{id}/complete` | Staff JWT | complete Receptionist Task. Service authorization checks include RECEP_TASK_VIEW. Checks may depend on request data and tenant scope. |
| receptionist | GET | `/api/v1/receptionist/dashboard` | Staff JWT | dashboard Receptionist Dashboard. Service authorization checks include RECEP_DASHBOARD_VIEW. Checks may depend on request data and tenant scope. |
| receptionist | GET | `/api/v1/receptionist/ipd/admissions` | Staff JWT | admissions Receptionist Ipd Read. Service authorization checks include RECEP_ADMISSION_VIEW. Checks may depend on request data and tenant scope. |
| receptionist | GET | `/api/v1/receptionist/ipd/beds` | Staff JWT | beds Receptionist Ipd Read. Service authorization checks include RECEP_BED_VIEW. Checks may depend on request data and tenant scope. |
| receptionist | GET | `/api/v1/receptionist/patient-directory` | Staff JWT | list Receptionist Patient Directory. Service authorization checks include RECEP_PATIENT_VIEW. Checks may depend on request data and tenant scope. |
| receptionist | GET | `/api/v1/receptionist/patient-lookup` | Staff JWT | by Hospital Patient Id Receptionist Patient Lookup. Subject to service authorization, tenant scope and subscription feature checks. |
| receptionist | POST | `/api/v1/receptionist/patient-lookup/aadhaar` | Staff JWT | by Aadhaar Number Receptionist Patient Lookup. Subject to service authorization, tenant scope and subscription feature checks. |
| receptionist | GET | `/api/v1/receptionist/patient-profile/{patientId}` | Staff JWT | get Profile Patient Profile. Service authorization checks include RECEP_PATIENT_VIEW. Checks may depend on request data and tenant scope. |
| receptionist | GET | `/api/v1/receptionist/worklist` | Staff JWT | get Worklist Daily Worklist. Service authorization checks include RECEP_WORKLIST_VIEW. Checks may depend on request data and tenant scope. |
| receptionist | GET | `/api/v1/shift-handovers` | Staff JWT | list Shift Handover. Service authorization checks include RECEP_HANDOVER_VIEW. Checks may depend on request data and tenant scope. |
| receptionist | POST | `/api/v1/shift-handovers` | Staff JWT | create Shift Handover. Service authorization checks include RECEP_HANDOVER_VIEW. Checks may depend on request data and tenant scope. |
| receptionist | GET | `/api/v1/shift-handovers/{id}` | Staff JWT | get Shift Handover. Service authorization checks include RECEP_HANDOVER_VIEW. Checks may depend on request data and tenant scope. |
| receptionist | POST | `/api/v1/shift-handovers/{id}/acknowledge` | Staff JWT | acknowledge Shift Handover. Service authorization checks include RECEP_HANDOVER_VIEW. Checks may depend on request data and tenant scope. |
| receptionist | POST | `/api/v1/shift-handovers/{id}/submit` | Staff JWT | submit Shift Handover. Service authorization checks include RECEP_HANDOVER_VIEW. Checks may depend on request data and tenant scope. |

### Reports

| Module | Method | Endpoint | Authentication | Description |
|---|---|---|---|---|
| Reports | GET | `/api/v1/reports` | Staff JWT | definitions Report. Subject to service authorization, tenant scope and subscription feature checks. |
| Reports | GET | `/api/v1/reports/{code}` | Staff JWT | run Report. Subject to service authorization, tenant scope and subscription feature checks. |
| Reports | POST | `/api/v1/reports/{code}/exports` | Staff JWT | request Export Report. Subject to service authorization, tenant scope and subscription feature checks. |
| Reports | GET | `/api/v1/reports/appointments` | Staff JWT | appointments Report. Subject to service authorization, tenant scope and subscription feature checks. |
| Reports | GET | `/api/v1/reports/exports` | Staff JWT | list Exports Report. Subject to service authorization, tenant scope and subscription feature checks. |
| Reports | GET | `/api/v1/reports/exports/{exportId}` | Staff JWT | get Export Report. Subject to service authorization, tenant scope and subscription feature checks. |
| Reports | GET | `/api/v1/reports/exports/{exportId}/content` | Staff JWT | content Report. Subject to service authorization, tenant scope and subscription feature checks. |
| Reports | POST | `/api/v1/reports/exports/{exportId}/download` | Staff JWT | issue Download Report. Subject to service authorization, tenant scope and subscription feature checks. |
| Reports | GET | `/api/v1/reports/ipd` | Staff JWT | ipd Report. Subject to service authorization, tenant scope and subscription feature checks. |
| Reports | GET | `/api/v1/reports/laboratory` | Staff JWT | laboratory Report. Subject to service authorization, tenant scope and subscription feature checks. |
| Reports | GET | `/api/v1/reports/occupancy` | Staff JWT | occupancy Report. Subject to service authorization, tenant scope and subscription feature checks. |
| Reports | GET | `/api/v1/reports/opd` | Staff JWT | opd Report. Subject to service authorization, tenant scope and subscription feature checks. |
| Reports | GET | `/api/v1/reports/outstanding` | Staff JWT | outstanding Report. Subject to service authorization, tenant scope and subscription feature checks. |
| Reports | GET | `/api/v1/reports/patient-billing` | Staff JWT | patient Billing Report. Subject to service authorization, tenant scope and subscription feature checks. |
| Reports | GET | `/api/v1/reports/patients` | Staff JWT | patients Report. Subject to service authorization, tenant scope and subscription feature checks. |
| Reports | GET | `/api/v1/reports/payments` | Staff JWT | payments Report. Subject to service authorization, tenant scope and subscription feature checks. |
| Reports | GET | `/api/v1/reports/radiology` | Staff JWT | radiology Report. Subject to service authorization, tenant scope and subscription feature checks. |
| Reports | GET | `/api/v1/reports/refunds` | Staff JWT | refunds Report. Subject to service authorization, tenant scope and subscription feature checks. |

### Roles & Permissions

| Module | Method | Endpoint | Authentication | Description |
|---|---|---|---|---|
| Roles & Permissions | GET | `/api/v1/permissions` | Staff JWT | list Permission. Service authorization checks include ROLE_VIEW. Checks may depend on request data and tenant scope. |
| Roles & Permissions | GET | `/api/v1/permissions/{permissionId}` | Staff JWT | get Permission. Service authorization checks include ROLE_VIEW. Checks may depend on request data and tenant scope. |
| Roles & Permissions | GET | `/api/v1/roles` | Staff JWT | list Role. Service authorization checks include ROLE_VIEW. Checks may depend on request data and tenant scope. |
| Roles & Permissions | POST | `/api/v1/roles` | Staff JWT | create Role. Service authorization checks include ROLE_CREATE. Checks may depend on request data and tenant scope. |
| Roles & Permissions | DELETE | `/api/v1/roles/{roleId}` | Staff JWT | delete Role. Service authorization checks include ROLE_REMOVE. Checks may depend on request data and tenant scope. |
| Roles & Permissions | GET | `/api/v1/roles/{roleId}` | Staff JWT | get Role. Service authorization checks include ROLE_VIEW. Checks may depend on request data and tenant scope. |
| Roles & Permissions | PUT | `/api/v1/roles/{roleId}` | Staff JWT | update Role. Service authorization checks include ROLE_UPDATE. Checks may depend on request data and tenant scope. |
| Roles & Permissions | GET | `/api/v1/roles/{roleId}/permissions` | Staff JWT | permissions Role. Service authorization checks include ROLE_VIEW. Checks may depend on request data and tenant scope. |
| Roles & Permissions | PUT | `/api/v1/roles/{roleId}/permissions` | Staff JWT | replace Permissions Role. Service authorization checks include ROLE_ASSIGN. Checks may depend on request data and tenant scope. |
| Roles & Permissions | POST | `/api/v1/users/{userId}/roles` | Staff JWT | assign User Role. Service authorization checks include ROLE_ASSIGN. Checks may depend on request data and tenant scope. |
| Roles & Permissions | DELETE | `/api/v1/users/{userId}/roles/{roleId}` | Staff JWT | remove User Role. Service authorization checks include ROLE_REMOVE. Checks may depend on request data and tenant scope. |

### SaaS Billing

| Module | Method | Endpoint | Authentication | Description |
|---|---|---|---|---|
| SaaS Billing | GET | `/api/v1/saas-coupons` | Staff JWT | list Saas Coupon. Subject to service authorization, tenant scope and subscription feature checks. |
| SaaS Billing | POST | `/api/v1/saas-coupons` | Staff JWT | create Saas Coupon. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| SaaS Billing | GET | `/api/v1/saas-coupons/{id}` | Staff JWT | get Saas Coupon. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| SaaS Billing | PUT | `/api/v1/saas-coupons/{id}` | Staff JWT | update Saas Coupon. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| SaaS Billing | PATCH | `/api/v1/saas-coupons/{id}/status` | Staff JWT | update Status Saas Coupon. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| SaaS Billing | GET | `/api/v1/saas-coupons/{id}/usages` | Staff JWT | list Usages Saas Coupon. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| SaaS Billing | GET | `/api/v1/saas-invoices` | Staff JWT | list Saas Invoice. Subject to service authorization, tenant scope and subscription feature checks. |
| SaaS Billing | POST | `/api/v1/saas-invoices` | Staff JWT | create Saas Invoice. Subject to service authorization, tenant scope and subscription feature checks. |
| SaaS Billing | GET | `/api/v1/saas-invoices/{id}` | Staff JWT | get Saas Invoice. Subject to service authorization, tenant scope and subscription feature checks. |
| SaaS Billing | POST | `/api/v1/saas-invoices/{id}/cancel` | Staff JWT | cancel Saas Invoice. Subject to service authorization, tenant scope and subscription feature checks. |
| SaaS Billing | POST | `/api/v1/saas-invoices/{id}/issue` | Staff JWT | issue Saas Invoice. Subject to service authorization, tenant scope and subscription feature checks. |
| SaaS Billing | GET | `/api/v1/saas-invoices/{invoiceId}/payments` | Staff JWT | list By Invoice Saas Payment. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| SaaS Billing | POST | `/api/v1/saas-invoices/{invoiceId}/payments` | Staff JWT | create Saas Payment. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| SaaS Billing | GET | `/api/v1/saas-invoices/{invoiceId}/receipts` | Staff JWT | list By Invoice Saas Receipt. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| SaaS Billing | GET | `/api/v1/saas-payments` | Staff JWT | list Saas Payment. Subject to service authorization, tenant scope and subscription feature checks. |
| SaaS Billing | GET | `/api/v1/saas-payments/{paymentId}` | Staff JWT | get Saas Payment. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| SaaS Billing | GET | `/api/v1/saas-receipts` | Staff JWT | list Saas Receipt. Subject to service authorization, tenant scope and subscription feature checks. |
| SaaS Billing | GET | `/api/v1/saas-receipts/{id}` | Staff JWT | get Saas Receipt. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| SaaS Billing | GET | `/api/v1/saas/coupons` | Staff JWT | list Saas Coupon. Subject to service authorization, tenant scope and subscription feature checks. |
| SaaS Billing | POST | `/api/v1/saas/coupons` | Staff JWT | create Saas Coupon. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| SaaS Billing | GET | `/api/v1/saas/coupons/{id}` | Staff JWT | get Saas Coupon. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| SaaS Billing | PUT | `/api/v1/saas/coupons/{id}` | Staff JWT | update Saas Coupon. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| SaaS Billing | PATCH | `/api/v1/saas/coupons/{id}/status` | Staff JWT | update Status Saas Coupon. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| SaaS Billing | GET | `/api/v1/saas/coupons/{id}/usages` | Staff JWT | list Usages Saas Coupon. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| SaaS Billing | GET | `/api/v1/saas/invoices` | Staff JWT | list Saas Invoice. Subject to service authorization, tenant scope and subscription feature checks. |
| SaaS Billing | POST | `/api/v1/saas/invoices` | Staff JWT | create Saas Invoice. Subject to service authorization, tenant scope and subscription feature checks. |
| SaaS Billing | GET | `/api/v1/saas/invoices/{id}` | Staff JWT | get Saas Invoice. Subject to service authorization, tenant scope and subscription feature checks. |
| SaaS Billing | POST | `/api/v1/saas/invoices/{id}/cancel` | Staff JWT | cancel Saas Invoice. Subject to service authorization, tenant scope and subscription feature checks. |
| SaaS Billing | POST | `/api/v1/saas/invoices/{id}/issue` | Staff JWT | issue Saas Invoice. Subject to service authorization, tenant scope and subscription feature checks. |
| SaaS Billing | GET | `/api/v1/saas/invoices/{invoiceId}/payments` | Staff JWT | list By Invoice Saas Payment. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| SaaS Billing | POST | `/api/v1/saas/invoices/{invoiceId}/payments` | Staff JWT | create Saas Payment. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| SaaS Billing | GET | `/api/v1/saas/payments` | Staff JWT | list Saas Payment. Subject to service authorization, tenant scope and subscription feature checks. |
| SaaS Billing | GET | `/api/v1/saas/payments/{paymentId}` | Staff JWT | get Saas Payment. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| SaaS Billing | GET | `/api/v1/saas/refunds` | Staff JWT | list Saas Refund. Subject to service authorization, tenant scope and subscription feature checks. |
| SaaS Billing | POST | `/api/v1/saas/refunds` | Staff JWT | create Saas Refund. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| SaaS Billing | POST | `/api/v1/saas/refunds/{refundId}/approve` | Staff JWT | approve Saas Refund. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| SaaS Billing | POST | `/api/v1/saas/refunds/{refundId}/process` | Staff JWT | process Saas Refund. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| SaaS Billing | GET | `/api/v1/saas/reports/coupons` | Staff JWT | coupons Saas Report. Subject to service authorization, tenant scope and subscription feature checks. |
| SaaS Billing | GET | `/api/v1/saas/reports/invoices` | Staff JWT | invoices Saas Report. Subject to service authorization, tenant scope and subscription feature checks. |
| SaaS Billing | GET | `/api/v1/saas/reports/outstanding` | Staff JWT | outstanding Saas Report. Subject to service authorization, tenant scope and subscription feature checks. |
| SaaS Billing | GET | `/api/v1/saas/reports/payments` | Staff JWT | payments Saas Report. Subject to service authorization, tenant scope and subscription feature checks. |
| SaaS Billing | GET | `/api/v1/saas/reports/refunds` | Staff JWT | refunds Saas Report. Subject to service authorization, tenant scope and subscription feature checks. |
| SaaS Billing | GET | `/api/v1/saas/reports/subscriptions` | Staff JWT | subscriptions Saas Report. Subject to service authorization, tenant scope and subscription feature checks. |
| SaaS Billing | POST | `/api/v1/webhooks/payments/saas` | Signed HMAC callback | process Payment Saas Payment Webhook. Signed callback: HMAC-SHA256 over timestamp + dot + exact JSON bytes; timestamp must be within 300 seconds. |

### staff

| Module | Method | Endpoint | Authentication | Description |
|---|---|---|---|---|
| staff | GET | `/api/v1/staff/{staffId}/access` | Staff JWT | get Access Staff. Service authorization checks include USER_VIEW. Checks may depend on request data and tenant scope. |
| staff | POST | `/api/v1/staff/{staffId}/access/password-reset` | Staff JWT | send Password Reset Staff. Service authorization checks include USER_UPDATE. Checks may depend on request data and tenant scope. |
| staff | POST | `/api/v1/staff/{staffId}/access/revoke-sessions` | Staff JWT | revoke Sessions Staff. Service authorization checks include USER_UPDATE. Checks may depend on request data and tenant scope. |
| staff | PATCH | `/api/v1/staff/{staffId}/access/status` | Staff JWT | update Account Status Staff. Service authorization checks include HOSPITAL_ADMIN, HOSPITAL_OWNER, USER_DISABLE, USER_UPDATE. Checks may depend on request data and tenant scope. |
| staff | POST | `/api/v1/staff/{staffId}/access/unlock` | Staff JWT | unlock Staff. Service authorization checks include USER_UPDATE. Checks may depend on request data and tenant scope. |
| staff | GET | `/api/v1/staff/{staffId}/checklist` | Staff JWT | get Checklist Staff. Service authorization checks include USER_VIEW. Checks may depend on request data and tenant scope. |
| staff | PATCH | `/api/v1/staff/{staffId}/checklist` | Staff JWT | update Checklist Staff. Service authorization checks include USER_UPDATE. Checks may depend on request data and tenant scope. |
| staff | GET | `/api/v1/staff/{staffId}/onboarding-summary` | Staff JWT | onboarding Summary Staff. Subject to service authorization, tenant scope and subscription feature checks. |
| staff | GET | `/api/v1/staff/{staffId}/professional-details` | Staff JWT | get Staff Professional Details. Service authorization checks include USER_VIEW. Checks may depend on request data and tenant scope. |
| staff | GET | `/api/v1/staff/{staffId}/profile` | Staff JWT | get Profile Staff. Service authorization checks include USER_VIEW. Checks may depend on request data and tenant scope. |
| staff | PATCH | `/api/v1/staff/{staffId}/profile` | Staff JWT | update Profile Staff. Service authorization checks include USER_UPDATE. Checks may depend on request data and tenant scope. |
| staff | PATCH | `/api/v1/staff/{staffId}/role` | Staff JWT | change Role Staff. Service authorization checks include USER_UPDATE. Checks may depend on request data and tenant scope. |
| staff | GET | `/api/v1/staff/audit` | Staff JWT | audit History Staff. Service authorization checks include STAFF_AUDIT_VIEW. Checks may depend on request data and tenant scope. |
| staff | GET | `/api/v1/staff/audit/recent` | Staff JWT | recent Audit Staff. Service authorization checks include STAFF_AUDIT_VIEW. Checks may depend on request data and tenant scope. |
| staff | GET | `/api/v1/staff/directory` | Staff JWT | list Directory Staff. Service authorization checks include USER_VIEW. Checks may depend on request data and tenant scope. |
| staff | GET | `/api/v1/staff/documents` | Staff JWT | list Documents Staff. Service authorization checks include USER_VIEW. Checks may depend on request data and tenant scope. |
| staff | POST | `/api/v1/staff/documents` | Staff JWT | upload Document Staff. Service authorization checks include DOCUMENT_UPLOAD, USER_UPDATE. Checks may depend on request data and tenant scope. |
| staff | DELETE | `/api/v1/staff/documents/{metadataId}` | Staff JWT | delete Document Staff. Service authorization checks include DOCUMENT_DELETE, USER_UPDATE. Checks may depend on request data and tenant scope. |
| staff | PATCH | `/api/v1/staff/documents/{metadataId}/verify` | Staff JWT | verify Document Staff. Service authorization checks include USER_UPDATE. Checks may depend on request data and tenant scope. |
| staff | GET | `/api/v1/staff/invitations` | Staff JWT | list Invitations Staff. Service authorization checks include USER_VIEW. Checks may depend on request data and tenant scope. |
| staff | GET | `/api/v1/staff/invitations/{id}` | Staff JWT | get Invitation Staff. Service authorization checks include USER_VIEW. Checks may depend on request data and tenant scope. |
| staff | POST | `/api/v1/staff/invitations/{id}/resend` | Staff JWT | resend Invitation Staff. Service authorization checks include USER_UPDATE. Checks may depend on request data and tenant scope. |
| staff | POST | `/api/v1/staff/invitations/{id}/revoke` | Staff JWT | revoke Invitation Staff. Service authorization checks include USER_UPDATE. Checks may depend on request data and tenant scope. |
| staff | POST | `/api/v1/staff/invitations/accept` | Staff JWT | accept Invitation Staff. Subject to service authorization, tenant scope and subscription feature checks. |
| staff | GET | `/api/v1/staff/invitations/validate` | Staff JWT | validate Invitation Staff. Subject to service authorization, tenant scope and subscription feature checks. |
| staff | POST | `/api/v1/staff/onboarding` | Staff JWT | onboard Staff. Service authorization checks include USER_CREATE, USER_UPDATE. Checks may depend on request data and tenant scope. |
| staff | GET | `/api/v1/staff/roles/options` | Staff JWT | list Role Options Staff. Service authorization checks include USER_VIEW. Checks may depend on request data and tenant scope. |
| staff | POST | `/api/v1/staff/shifts/assignments` | Staff JWT | assign Shift Staff. Service authorization checks include USER_UPDATE. Checks may depend on request data and tenant scope. |
| staff | PATCH | `/api/v1/staff/shifts/assignments/{shiftId}` | Staff JWT | update Shift Staff. Service authorization checks include USER_UPDATE. Checks may depend on request data and tenant scope. |
| staff | POST | `/api/v1/staff/shifts/assignments/{shiftId}/cancel` | Staff JWT | cancel Shift Staff. Service authorization checks include USER_UPDATE. Checks may depend on request data and tenant scope. |
| staff | GET | `/api/v1/staff/shifts/definitions` | Staff JWT | list Definitions Staff. Service authorization checks include USER_VIEW. Checks may depend on request data and tenant scope. |
| staff | POST | `/api/v1/staff/shifts/definitions` | Staff JWT | create Definition Staff. Service authorization checks include USER_UPDATE. Checks may depend on request data and tenant scope. |
| staff | PATCH | `/api/v1/staff/shifts/definitions/{definitionId}` | Staff JWT | update Definition Staff. Service authorization checks include USER_UPDATE. Checks may depend on request data and tenant scope. |
| staff | POST | `/api/v1/staff/shifts/definitions/{definitionId}/deactivate` | Staff JWT | deactivate Definition Staff. Service authorization checks include USER_UPDATE. Checks may depend on request data and tenant scope. |
| staff | GET | `/api/v1/staff/shifts/week-schedule` | Staff JWT | week Schedule Staff. Service authorization checks include USER_VIEW. Checks may depend on request data and tenant scope. |

### Subscriptions

| Module | Method | Endpoint | Authentication | Description |
|---|---|---|---|---|
| Subscriptions | GET | `/api/v1/hospital-admin/subscription-access` | Staff JWT | status Hospital Admin Subscription Access. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope. |
| Subscriptions | POST | `/api/v1/owner/subscriptions/{subscriptionId}/renew` | Staff JWT | renew Owner Subscription. Service authorization checks include HOSPITAL_OWNER. Checks may depend on request data and tenant scope. |
| Subscriptions | GET | `/api/v1/subscriptions` | Staff JWT | list Subscription. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| Subscriptions | POST | `/api/v1/subscriptions` | Staff JWT | create Subscription. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| Subscriptions | GET | `/api/v1/subscriptions/{id}` | Staff JWT | get Subscription. Subject to service authorization, tenant scope and subscription feature checks. |
| Subscriptions | POST | `/api/v1/subscriptions/{id}/activate` | Staff JWT | activate Subscription. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| Subscriptions | POST | `/api/v1/subscriptions/{id}/cancel` | Staff JWT | cancel Subscription. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| Subscriptions | POST | `/api/v1/subscriptions/{id}/pause` | Staff JWT | pause Subscription. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| Subscriptions | POST | `/api/v1/subscriptions/{id}/resume` | Staff JWT | resume Subscription. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| Subscriptions | POST | `/api/v1/subscriptions/{id}/status` | Staff JWT | change Status Subscription. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |

### superadmin

| Module | Method | Endpoint | Authentication | Description |
|---|---|---|---|---|
| superadmin | GET | `/api/v1/companies` | Staff JWT | list Company. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| superadmin | POST | `/api/v1/companies` | Staff JWT | create Company. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| superadmin | GET | `/api/v1/companies/{id}` | Staff JWT | get Company. Subject to service authorization, tenant scope and subscription feature checks. |
| superadmin | PUT | `/api/v1/companies/{id}` | Staff JWT | update Company. Subject to service authorization, tenant scope and subscription feature checks. |
| superadmin | PATCH | `/api/v1/companies/{id}/status` | Staff JWT | change Status Company. Subject to service authorization, tenant scope and subscription feature checks. |
| superadmin | GET | `/api/v1/companies/current` | Staff JWT | current Company. Subject to service authorization, tenant scope and subscription feature checks. |
| superadmin | GET | `/api/v1/features` | Staff JWT | list Feature. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| superadmin | POST | `/api/v1/features` | Staff JWT | create Feature. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| superadmin | GET | `/api/v1/features/{id}` | Staff JWT | get Feature. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| superadmin | PUT | `/api/v1/features/{id}` | Staff JWT | update Feature. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| superadmin | GET | `/api/v1/plans` | Staff JWT | list Plan. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |
| superadmin | POST | `/api/v1/plans` | Staff JWT | create Plan. Subject to service authorization, tenant scope and subscription feature checks. |
| superadmin | DELETE | `/api/v1/plans/{id}` | Staff JWT | delete Plan. Subject to service authorization, tenant scope and subscription feature checks. |
| superadmin | GET | `/api/v1/plans/{id}` | Staff JWT | get Plan. Subject to service authorization, tenant scope and subscription feature checks. |
| superadmin | PUT | `/api/v1/plans/{id}` | Staff JWT | update Plan. Subject to service authorization, tenant scope and subscription feature checks. |
| superadmin | GET | `/api/v1/plans/{planId}/features` | Staff JWT | list Plan Feature. Subject to service authorization, tenant scope and subscription feature checks. |
| superadmin | PUT | `/api/v1/plans/{planId}/features` | Staff JWT | replace Plan Feature. Subject to service authorization, tenant scope and subscription feature checks. |
| superadmin | POST | `/api/v1/super-admin/hospital-provisioning` | Staff JWT | provision Hospital Provisioning. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope. |

### Users

| Module | Method | Endpoint | Authentication | Description |
|---|---|---|---|---|
| Users | GET | `/api/v1/users` | Staff JWT | list User. Service authorization checks include USER_VIEW. Checks may depend on request data and tenant scope. |
| Users | POST | `/api/v1/users` | Staff JWT | create User. Service authorization checks include USER_CREATE. Checks may depend on request data and tenant scope. |
| Users | GET | `/api/v1/users/{userId}` | Staff JWT | get User. Service authorization checks include USER_VIEW. Checks may depend on request data and tenant scope. |
| Users | PUT | `/api/v1/users/{userId}` | Staff JWT | update User. Service authorization checks include USER_UPDATE. Checks may depend on request data and tenant scope. |
| Users | DELETE | `/api/v1/users/{userId}/branches/{branchId}` | Staff JWT | remove Branch User. Service authorization checks include USER_UPDATE. Checks may depend on request data and tenant scope. |
| Users | POST | `/api/v1/users/{userId}/branches/{branchId}` | Staff JWT | assign Branch User. Service authorization checks include USER_UPDATE. Checks may depend on request data and tenant scope. |
| Users | DELETE | `/api/v1/users/{userId}/departments/{departmentId}` | Staff JWT | remove Department User. Service authorization checks include USER_UPDATE. Checks may depend on request data and tenant scope. |
| Users | POST | `/api/v1/users/{userId}/departments/{departmentId}` | Staff JWT | assign Department User. Service authorization checks include USER_UPDATE. Checks may depend on request data and tenant scope. |
| Users | POST | `/api/v1/users/{userId}/reset-password` | Staff JWT | reset Password User. Service authorization checks include USER_UPDATE. Checks may depend on request data and tenant scope. |
| Users | PATCH | `/api/v1/users/{userId}/status` | Staff JWT | change Status User. Service authorization checks include INACTIVE. Checks may depend on request data and tenant scope. |
| Users | POST | `/api/v1/users/{userId}/unlock` | Staff JWT | unlock User. Service authorization checks include USER_UPDATE. Checks may depend on request data and tenant scope. |


Owner IPD pricing, package activation and financial API details: [OWNER-IPD-PRICING-API.md](docs/OWNER-IPD-PRICING-API.md).
