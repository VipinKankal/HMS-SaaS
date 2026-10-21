# Smart patient registration and family-linking report

Executed: 2026-10-21. Status: **PARTIAL — NOT PRODUCTION READY**.

## Implemented safely

| Area | Status | Evidence |
|---|---|---|
| Mobile / identifier-aware search | PASS | `PatientService.list` now uses the existing tenant-scoped contact-and-identifier search when `q` is provided. The receptionist registration page checks a mobile number only after seven characters. |
| Duplicate protection | PASS | Possible identity and mobile matches are presented to a human. The UI explicitly says that a shared mobile number does not prove duplicate identity; it never merges records. |
| Canonical family relationship API | PASS (compile-verified) | New forward migration `V48__patient_family_relationships.sql`, entity, repository, DTOs, service and controller provide tenant-scoped create/list/delete under `/api/v1/patients/{patientId}/family-relationships`. |
| Explicit family confirmation | PASS | Registration offers `Unrelated`, `Verify later`, and explicit `Confirm family relationship` choices. A relationship can be saved only after selection of an existing patient and a relationship type. |
| Patient-profile family management | PASS | Profile now searches canonical patients, creates a confirmed relationship, lists it, and permits unlinking through the same canonical service. |
| Patient contact persistence | PASS (contract-verified) | Registration uses existing `POST /api/v1/patients/{patientId}/contacts` with the actual `PatientContactRequest` contract; contacts are created unverified. |

## Reused architecture

No parallel patient, authentication, Axios, routing, or query layer was created. The UI uses the existing `patientService`, shared Axios client, TanStack Query, receptionist pages and UI primitives.

Modified or added files:

- `backend/src/main/resources/db/migration/V48__patient_family_relationships.sql`
- `backend/src/main/java/com/hms/patient/{entity,repository,service,controller,dto}/PatientFamilyRelationship*`
- `backend/src/main/java/com/hms/patient/service/PatientService.java`
- `frontend/src/services/patient.js`
- `frontend/src/hospital/roles/receptionist/pages/{RegistrationPage,PatientProfilePage}.jsx`

## API contract evidence

| Method | Path | Use |
|---|---|---|
| GET | `/api/v1/patients?q=` | Canonical name/MRN/contact/identifier candidate search, tenant scoped. |
| POST | `/api/v1/patients` | Canonical patient creation. |
| POST | `/api/v1/patients/{patientId}/contacts` | Mobile contact creation (`contactType`, `contactValue`, `isPrimary`, `verified`). |
| GET/POST | `/api/v1/patients/{patientId}/family-relationships` | View/create explicit family links. |
| DELETE | `/api/v1/patients/{patientId}/family-relationships/{relationshipId}` | Remove an explicit family link. |

The relationship service requires both records to belong to the authenticated organization, rejects self-links and duplicate directed links, and emits audit events. It does not grant access to the related patient's clinical data.

## Verification

| Command | Result |
|---|---|
| `backend: mvn compile` using configured Java 25 | PASS. Family-linking classes compiled. |
| `frontend: npm run build` | PASS. 1,796 modules transformed. JavaScript: 754.17 kB / 204.99 kB gzip. Vite reports the existing >500 kB chunk warning. |
| `frontend: npm test -- --run` | PASS. 3 files, 32 tests. React Router future-flag warnings only. |
| PostgreSQL migration / integration tests | NOT RUN. No real database migration was executed in this work. Earlier isolated test execution remained blocked before tests by Java test-class/runtime version mismatch. |
| Authenticated browser E2E | NOT RUN. No authorized test credentials or isolated live fixture were supplied. |

## Remaining blockers and boundaries

1. `V48` has not been applied to a PostgreSQL environment, so its Flyway validation and database behavior need real integration testing before release.
2. Mobile/contact and family creation occur through separate existing APIs. If the secondary request fails, the patient remains created and the UI reports the incomplete follow-up accurately; a server-side transactional registration workflow would need a separately approved canonical contract.
3. Aadhaar/ABHA verification, OCR, consent capture, address normalization, broader demographic fields and relationship evidence upload are not implemented or claimed.
4. Tenant scoping is implemented. Branch-level patient visibility must be verified against the organization’s approved patient-scope policy before production.
5. Add dedicated unit, accessibility and browser E2E coverage for the new registration and family-linking controls.

No Git branch, commit, deployment, database reset, Flyway clean, or Flyway repair was performed.
