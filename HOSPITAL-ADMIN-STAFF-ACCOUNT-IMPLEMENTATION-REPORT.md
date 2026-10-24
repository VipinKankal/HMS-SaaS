# Hospital Admin Staff Account Implementation Report

Date: 2026-10-24

## Scope and audit findings

The audit found an existing branch-scoped staff onboarding API at `POST /api/v1/staff/onboarding`, a staff directory at `GET /api/v1/staff/directory`, existing organization/branch scope enforcement, tenant RBAC provisioning, invitation validation/acceptance/resend/revoke, password activation, document metadata, onboarding checklists, audit events, and an existing Doctor profile. The existing role catalog uses `DOCTOR`, `ACCOUNTANT`, `RECEPTIONIST`, `LAB_TECHNICIAN`, and `RADIOLOGIST`; the UI label “Laboratory Staff” maps to `LAB_TECHNICIAN`.

## Implemented

- Four-step Hospital Admin wizard with personal, professional, assignment, login/setup, review, validation, loading/error states, unsaved-change warning, and invitation choice.
- Role-specific forms for all five supported staff roles; no consultation-fee editing is exposed.
- Server-side professional details extension with registration-authority uniqueness, credential status, joining/employment data, and tenant/branch indexes.
- Backend-generated employee codes when omitted.
- Idempotency via tenant-scoped `requestKey` and persisted request result.
- Deferred invitation creation and existing resend/revoke workflow.
- Invitation TTL default reduced to 48 hours; resend invalidates the previous token hash and resets expiry.
- Acceptance checks account state, organization, active branch assignment, and single-use token state.
- Private document upload validation for size, MIME type, extension, and PDF/PNG/JPEG signatures.
- Credential gate for clinical consultation completion and radiology finalization; account activation remains separate from credential verification.
- Directory rows now include invitation state, credential state, joining date, department and branch context.
- Professional details endpoint: `GET /api/v1/staff/{staffId}/professional-details`.
- Frontend cache invalidation after creation and profile display of professional details.

## Files added or changed

Backend additions include `V66__staff_professional_details.sql`, `StaffProfessionalDetailsRequest`, `StaffProfessionalDetailsService`, `StaffProfessionalDetailsController`, and `StaffClinicalCredentialPolicy`. Existing staff onboarding, invitation, directory, document, clinical, radiology, DTO, repository, and integration-test files were extended.

Frontend additions include `staffForm.js`, `StaffFields.jsx`, and `staff-account.test.jsx`. `OnboardingPage.jsx`, `DirectoryPage.jsx`, `StaffProfilePage.jsx`, and `staff.api.js` were extended.

## Actual API contract

Creation remains `POST /api/v1/staff/onboarding`. The payload retains the existing identity fields and adds `professionalDetails`, `sendInvitation`, and `requestKey`. The response remains `StaffOnboardResponse` with staff, account, branch, invitation ID/status, and expiry. Existing invitation routes are under `/api/v1/staff/invitations`; acceptance uses `/api/v1/staff/invitations/accept` and validation uses `/api/v1/staff/invitations/validate`.

## Verification

| Area | Status | Evidence |
|---|---|---|
| Backend compilation | PASS | Maven compile, `BUILD SUCCESS` |
| Frontend staff component tests | PASS | 11 tests passed |
| Frontend production build | PASS | Vite build completed |
| Existing clinical/radiology unit tests | PASS | Clinical and radiology tests passed in targeted run |
| PostgreSQL staff integration suite | BLOCKED | Disposable PostgreSQL run started, but the captured log did not reach a final Surefire summary before the test process ended; rerun is required |
| Full frontend lint | FAIL (pre-existing scope) | Four unrelated errors in Owner/Super Admin files; staff changes introduced no reported lint errors |
| Browser E2E | NOT RUN | Requires running backend, SMTP/inbox, and seeded browser environment |
| SMTP delivery | NOT RUN | No external SMTP delivery environment was available |

## Role status

| Staff Role | Frontend | Backend | Invitation | E2E |
|---|---|---|---|---|
| Doctor | PASS | PASS | PASS | NOT RUN |
| Accountant | PASS | PASS | PASS | NOT RUN |
| Receptionist | PASS | PASS | PASS | NOT RUN |
| Laboratory Staff (`LAB_TECHNICIAN`) | PASS | PASS | PASS | NOT RUN |
| Radiologist | PASS | PASS | PASS | NOT RUN |

## Remaining blockers

The integration suite and browser E2E flows need a clean rerun with a disposable PostgreSQL/SMTP environment and a final Surefire summary. Full-project lint also needs unrelated pre-existing Owner/Super Admin JSX escaping errors corrected. Production readiness is therefore **not claimed** until those checks pass.
