# HMS SaaS — Complete Project Work Audit

Audit date: 2026-10-11
Auditor: opencode (AI assistant)
Repository: `D:\HMS-SaaS`
Report file: `docs/Complete-Project-Work-Audit.md`

> This is a fresh, full-repository audit that supersedes the point-in-time snapshot in
> `docs/Project-Remaining-Work-Audit.md` (2026-10-10). It includes the global-reference-master
> slice added on 2026-10-11. It does not modify any authoritative specification or decision
> record.

---

## 1. Project Overview

**Purpose.** A production-grade, multi-tenant **Hospital Management System delivered as SaaS**.
Multiple hospitals/organizations share one platform with strict tenant isolation. It covers
OPD, IPD, Laboratory, Radiology/DICOM, patient billing, SaaS billing, documents, notifications,
audit, reporting and a separate patient portal.

**Business hierarchy.**

```
SaaS Company
  └── Organization (Hospital / tenant)
        └── Branch (physical location)
              └── Departments / Users / Operations
  └── Plans / Features / Subscriptions (branch-level)
```

**Delivered structure today.** The project is specification-first. Eight authoritative
documents define the product; the codebase realises the **foundation + complete 103-table
schema** and, as of this audit, the **first two production REST slices**.

**Overall maturity.**

| Area | State |
| --- | --- |
| Specifications (Docs 01–08) | Present and authoritative |
| Database schema (103 tables) | Complete and catalog-verified |
| JPA entity + repository mappings | Complete (103/103) |
| Business services / REST controllers | Started (2 modules) |
| Authentication workflow | Primitives only (no login/refresh endpoints) |
| RBAC enforcement | Not implemented (blocked) |
| Frontend | Empty |
| Git history | None (0 commits) |

---

## 2. Technology Stack & Architecture

**Backend**

| Component | Technology |
| --- | --- |
| Language | Java 21 |
| Framework | Spring Boot 4.1.1 |
| Build | Maven 3.10 |
| Web | Spring Web MVC |
| Persistence | Spring Data JPA / Hibernate |
| Security | Spring Security + OAuth2 Resource Server (JWT, RS256) |
| Validation | Jakarta Bean Validation |
| Migration | Flyway |
| API docs | springdoc-openapi 3.1.1 |
| Testing | JUnit 5, Mockito, MockMvc, Testcontainers (PostgreSQL) |

**Database.** PostgreSQL 14+. 103 canonical tables. Flyway migrations V1–V8.

**Architecture style.** Multi-tenant **modular monolith** — one Spring Boot application with
clearly separated packages per business module, designed so modules can later be extracted
into microservices.

**Runtime layout (from Document 03).**

```
Client -> Security Filter Chain -> Tenant Context -> Controller -> DTO Validation
      -> Service -> Authorization/Business Rules -> Repository -> PostgreSQL
External: Redis, Queue/Worker, Object Storage, PACS, Email/SMS/Payment providers
```

**Not yet present in code:** Redis, queue/worker, object storage, PACS client, payment/notification
provider abstractions.

---

## 3. Repository Structure

```
D:\HMS-SaaS
├── .git/                     (initialised, 0 commits)
├── .vscode/
├── backend/                  Spring Boot application
│   ├── pom.xml
│   ├── docker-compose.yml     PostgreSQL service (dev)
│   ├── README.md
│   └── src/main, src/test
├── docs/                     20 markdown files (specs + audit/decision records)
├── frontend/                 empty (0 files)
├── .gitignore
└── README.md
```

**Backend source size (main):** ~268 Java files (includes package-info), **103 `@Entity`**,
**103 Spring Data repositories**, **2 business `@RestController`**, **4 `@Service`**
(JWT access-token service, subscription transition policy, 2 master services).
**Test source:** 10 test classes. **Frontend:** 0 files.

---

## 4. Database

**Migrations (`backend/src/main/resources/db/migration`):**

| File | Role |
| --- | --- |
| `V1__database_foundation.sql` | Infrastructure baseline |
| `V2__batch_1_company_organization_branch.sql` | tables 1–6 (company/org/branch/plans/features/plan_features) |
| `V3__batch_2_plan_feature_catalog.sql` | plan/feature catalog |
| `V4__batch_3_tables_7_20.sql` | tables 7–20 |
| `V5__batch_4_tables_21_44.sql` | tables 21–44 (patients, masters, doctor, appointments, clinical) |
| `V6__batch_5_tables_45_70.sql` | tables 45–70 (IPD, lab, radiology, DICOM) |
| `V7__batch_6_tables_71_103.sql` | tables 71–103 (patient/SaaS billing, notifications, portal, docs, audit) |
| `V8__apply_approved_schema_corrections.sql` | `hospital_settings.legal_name NOT NULL`; drops `uq_doctor_profiles_user_id` |

**Implemented database rules.**

- UUIDv4 IDs are **application-assigned** (no DB defaults); timestamps app-owned.
- Only explicitly listed foreign keys are created (11 FK targets verified).
- Conservative defaults; unresolved nullability left nullable.
- Verified against disposable PostgreSQL 14 (Testcontainers): exact 103-table / 1,104-column
  catalog, types/sizes/precision, PKs, explicit FK targets, approved Batch 1/2 uniqueness,
  and absence of unapproved checks/indexes/defaults.

**Not yet done.** Field-level nullability for unmarked columns (D-02), broader FK
inventory/actions (D-03/D-04), tenant-consistency constraints, business indexes, conditional
uniqueness, retention/concurrency rules — all pending owner decisions.

**Anomalies noted.**

- `backend/src/main/java/com/hms/opd copy/package-info.java` — stray duplicate folder
  (looks like an accidental copy of `opd`). Harmless but should be removed.
- `docker-compose.yml` declares an unused volume `hms_saas_mysql_data` (legacy MySQL reference)
  while the stack is PostgreSQL-only.

---

## 5. Backend Modules

**Package inventory (`com.hms`):** `appointment, audit, auth, branch, clinical, common,
company, dicom, doctor, document, ipd, laboratory, master, notification, opd, organization,
patient, patientbilling, patientportal, radiology, rbac, saasbilling, subscription, user`
(plus the stray `opd copy`).

**Per-module realisation:** every business module currently contains **entities + repositories
only** (schema-level). No domain services or controllers exist except `master`.

| Module | Java files | Status |
| --- | --- | --- |
| common | 26 | Infrastructure implemented |
| patientbilling | 25 | Schema only |
| saasbilling | 21 | Schema only |
| master | 19 | **Partially implemented (gender + blood group)** |
| ipd / laboratory | 17 each | Schema only |
| radiology | 15 | Schema only |
| clinical | 13 | Schema only |
| doctor / patient / user | 11 each | Schema only |
| subscription | 10 | State policy implemented; no API |
| rbac | 9 | Schema only |
| dicom / document / notification / opd / organization / patientportal | 7 each | Schema only |
| appointment / audit / branch | 5 each | Schema only |
| company | 3 | Schema only |
| auth | 1 | package-info only |

**`common` infrastructure (implemented):**

- `config/`: `SecurityFoundationConfig` (filter chain + method security + BCrypt-12 encoder),
  `JacksonConfiguration` (explicit Jackson 2 `ObjectMapper`).
- `security/`: `JwtKeyConfiguration` (RS256 key loading / ephemeral dev key),
  `JwtAccessTokenService` (15-min access tokens), `JwtAccessTokenClaims`.
- `response/`: `ApiResponse`, `ApiErrorResponse`, `ApiError`, `ApiErrorResponseWriter`,
  `PageResponse` (new).
- `exception/`: `GlobalExceptionHandler`, `InvalidStateTransitionException`,
  `ResourceNotFoundException` (new).
- `persistence/`: `ApplicationAssignedUuidAuditEntity` (UUID + created/updated mapping).
- `web/`: `RequestIdFilter` (validates/generates `X-Request-Id`, MDC, error envelope).
- Empty placeholder packages: `audit`, `tenant`, `validation`, `pagination`, `util`, `enums`.

---

## 6. API Layer

**Base path:** `/api/v1`. **Current production routes (2 controllers):**

| Method | Path | Module |
| --- | --- | --- |
| GET | `/api/v1/gender-masters` | master |
| GET | `/api/v1/gender-masters/{id}` | master |
| POST | `/api/v1/gender-masters` | master |
| PUT | `/api/v1/gender-masters/{id}` | master |
| GET | `/api/v1/blood-group-masters` | master |
| GET | `/api/v1/blood-group-masters/{id}` | master |
| POST | `/api/v1/blood-group-masters` | master |
| PUT | `/api/v1/blood-group-masters/{id}` | master |

**Response contract.** Standard success envelope (`success, data, message, timestamp, requestId`)
and error envelope (`success, error{code,message,details}, timestamp, requestId`). Pagination
default 20, maximum 100 (clamped).

**Error handling.** Validation → 400 `VALIDATION_ERROR`; malformed body → 400 `INVALID_REQUEST`;
unknown route → 404 `RESOURCE_NOT_FOUND`; domain miss → 404 (e.g. `GENDER_MASTER_NOT_FOUND`);
malformed path/query type → 400 `INVALID_REQUEST`; access denied → 403 `FORBIDDEN`;
unauthenticated → 401 `UNAUTHORIZED`; invalid state transition → 409 `INVALID_STATE_TRANSITION`;
unexpected → 500 `INTERNAL_SERVER_ERROR`. All include `requestId`.

**Health.** `/actuator/health` (UP, DB component when a datasource is present).

**Documented but not implemented** (Document 04): auth, me, companies, organizations, branches,
departments, users, roles, permissions, patients, doctors, appointments, OPD, consultations,
diagnoses, prescriptions, admissions, wards/rooms/beds, lab, radiology, DICOM, patient-billing,
saas-billing, subscriptions, notifications, documents, patient-portal, audit.

---

## 7. Authentication

**Implemented primitives:**

- RS256 signing/verification (`JwtKeyConfiguration`); ≥2048-bit key enforced for prod/staging;
  ephemeral key generated for dev/test.
- Short-lived access tokens (`JwtAccessTokenService`, 15 minutes) with claims: `sub`, `userId`,
  `roles`, `tokenVersion`, optional `organizationId`/`branchId`, `iat`, `exp`, `jti`.
- BCrypt password encoder (strength 12); salted adaptive hashing verified by tests.
- Stateless security; every non-public route requires authentication; OAuth2 resource server
  validates bearer JWTs.

**Not implemented (blocked by P0-3):**

- `POST /api/v1/auth/login`, `/refresh`, `/logout`, `/change-password`.
- Refresh-token storage (hash), rotation/revocation, lockout, rate limiting.
- `users` vs `user_credentials` separation is mapped in schema but no workflow uses it.

**Note.** The current 15-minute lifetime and BCrypt-12 are implementation defaults, **not**
approved production policy.

---

## 8. Permissions / RBAC

- Method security is enabled (`@EnableMethodSecurity`) but **no authority mapping exists**.
- No permission loading, no role→permission evaluation, no tenant/branch/resource-ownership
  checks, no feature/subscription enforcement in code.
- The authorization formula from the specification
  (`Authentication AND Org Match AND Branch Access AND Role Active AND Permission AND
  Feature Enabled AND Resource Ownership AND Business Rule`) is **not yet enforced**.
- Because of this, the newly added master write endpoints currently require only
  **authentication** (recorded as an OPEN DECISION).

**Status:** Blocked by owner decisions P0-4 / P0-5 / P0-6.

---

## 9. Frontend

- `frontend/` exists but contains **0 files**.
- No framework, build tool, or components chosen yet.
- Depends on backend APIs and auth/session decisions; also blocked by environment
  (Node/npm not established in this workflow).

---

## 10. Testing

**Test classes (10):**

| Test | Purpose | Result |
| --- | --- | --- |
| `HmsSaasApplicationTests` | Context, request-id, error envelopes, JWT filter, validation | 20 passed |
| `PasswordEncoderConfigurationTest` | BCrypt hashing | 1 passed |
| `JwtAccessTokenServiceTest` | Token issuance/claims/expiry | 4 passed |
| `JwtKeyConfigurationTest` | Key config validation | 4 passed |
| `DoctorScheduleMappingTest` | Entity mapping (short/time/jsonb) | 2 passed |
| `SubscriptionStateTransitionPolicyTest` | State graph | 2 passed |
| `DatabaseFoundationIntegrationTests` | Flyway + 103-table catalog (Testcontainers) | **3 skipped (no Docker)** |
| `GenderMasterServiceTest` | Service logic, pagination clamp | 7 passed |
| `BloodGroupMasterServiceTest` | Service logic | 3 passed |
| `MasterControllerWebTest` | Controller envelope/validation/404 (standalone MockMvc) | 7 passed |

**Latest run** (`mvn -o test`): **53 run, 3 skipped, 0 failures, 0 errors — BUILD SUCCESS.**

**Gaps.** No persistence-level test for the master slice (needs Docker/PostgreSQL). No security
tests for the new endpoints (blocked by RBAC decision). No end-to-end workflow tests yet.

---

## 11. Build & Configuration

- `pom.xml`: Spring Boot 4.1.1 parent, Java 21, starters webmvc/actuator/data-jpa/validation/
  security/oauth2-resource-server/flyway, springdoc, PostgreSQL driver; test: starter-test,
  webmvc-test, Testcontainers PostgreSQL 2.0.5.
- **Profiles:** `dev` (default, requires `HMS_DB_*`), `test` (DataSource/JPA/Flyway excluded —
  database-less), `staging`, `prod` (require `DB_*` + `HMS_JWT_PRIVATE_KEY_LOCATION`).
- **Flyway** enabled in all profiles; `ddl-auto: none`.
- **docker-compose.yml:** single PostgreSQL 14 service (persistent named volume — not disposable).
- Logging: request-id-aware console pattern; no secrets logged.

---

## 12. Changes Made So Far

### 12.1 Database foundation (before this session)

- V1–V7 create the 103 canonical tables; V8 applies approved corrections
  (`hospital_settings.legal_name NOT NULL`, drops unresolved `doctor_profiles.user_id` unique).
- JPA entities + Spring Data repositories for all 103 tables.
- Corrected mappings: `DoctorSchedule` (`SMALLINT`/`TIME`), `PlanFeature.limits_json` (JSONB),
  `HospitalSetting.legalName` non-null.
- Catalog verification test parsing Document 02 (103 tables / 1,104 columns).

### 12.2 Backend error/security foundation (before this session)

- Standard API error envelope + `ApiErrorResponseWriter`.
- Request-ID filter (validate/generate, MDC, reject invalid).
- Consistent 400/401/403/404/500 responses with request IDs.
- Method security enabled + BCrypt-12 password encoder.
- JWT RS256 key + access-token service with tests.
- Explicit Jackson 2 `ObjectMapper` bean (resolved Boot 4 Jackson 2/3 mismatch).
- `SubscriptionStateTransitionPolicy` (TRIAL→ACTIVE→PAUSED/EXPIRED/CANCELLED graph; 409 on invalid).

### 12.3 Global reference masters slice (this session, 2026-10-11)

**New features — first production REST endpoints.**

- Full vertical slice for `gender_masters` and `blood_group_masters`
  (entity → repository → DTO → mapper → service → controller), 8 endpoints.
- Shared `PageResponse`; `ResourceNotFoundException`; extended `GlobalExceptionHandler`
  (domain 404, malformed parameter 400).
- Repository paging queries (`findByStatus`).
- 17 new tests (service unit tests + standalone MockMvc web tests).
- `HmsSaasApplicationTests` updated with `@MockitoBean` repository overrides so the
  database-less foundation context still starts.

**Files added (16) / modified (4):** see §12.4.

### 12.4 Files changed in the masters slice

Added (main): `common/response/PageResponse.java`,
`common/exception/ResourceNotFoundException.java`, `master/GenderMaster{Request,Response,Mapper,Service,Controller}.java`,
`master/BloodGroupMaster{Request,Response,Mapper,Service,Controller}.java`.
Added (test): `master/GenderMasterServiceTest.java`, `master/BloodGroupMasterServiceTest.java`,
`master/MasterControllerWebTest.java`. Added (doc): `docs/Master-Reference-Masters-Slice-Worklog.md`.

Modified: `common/exception/GlobalExceptionHandler.java`, `master/GenderMasterRepository.java`,
`master/BloodGroupMasterRepository.java`, `test/.../HmsSaasApplicationTests.java`.

### 12.5 Bug fixes / hardening

- Boot 4 Jackson 2/3 mismatch fixed via explicit `ObjectMapper` bean.
- `PlanFeature.limits_json` VARCHAR→JSONB binding fix.
- `DoctorSchedule` type mapping fix.
- V8 correction for `hospital_settings.legal_name`.
- Domain 404 + parameter type-mismatch handling added (avoids 500 on bad input).

### 12.6 Performance improvements

- None specifically benchmarked. Pagination enforced (default 20 / max 100) as a guard.
- No caching, indexing, or query tuning beyond primary/unique keys (pending decisions).

---

## 13. Git History

- Repository is initialised on branch `main` but has **0 commits** — no history to audit.
- `git status`: everything (`backend/`, `docs/`, `frontend/`, `README.md`, `.gitignore`) is
  **untracked**.
- Implication: no versioned checkpoints, no PRs, diffs, or release tags. This audit's
  "changes" are reconstructed from the working tree and worklog documents.

---

## 14. Known Issues / Observations

1. **Stray folder** `com/hms/opd copy/` (accidental duplicate) — remove.
2. **Unused MySQL volume** in `docker-compose.yml` — clean up.
3. **No Git history** — no commits/review trail.
4. **Database-less test coupling** — `HmsSaasApplicationTests` must mock every new
   JPA-backed repository; will not scale as modules grow. Needs a dedicated test strategy.
5. **Frontend entirely absent.**
6. **Docker unavailable** in this environment → Testcontainers DB verification not executed
   here; skipped tests are not evidence.
7. **No tenant/audit enforcement** on the new endpoints (pending P0-4 / D-11).

---

## 15. Open Decisions / Blockers

**Owner decisions (P0):** P0-1 tenant/branch scope, P0-2 identity/email normalization,
P0-3 auth + refresh-token lifecycle, P0-4 RBAC evaluation, P0-5 permission freshness,
P0-6 branch membership/selection.

**Database decisions:** D-02 unmarked nullability, D-03/D-04 FK inventory/actions, D-05
uniqueness scopes, D-06 status lifecycles, D-07 indexes, D-11 audit/redaction, retention/
concurrency.

**Masters slice OPEN DECISIONS:** endpoints unspecified in Document 04; API-required
`code`/`name`; no code-uniqueness enforcement; free-form status; authentication-only writes;
no audit record.

**Environment blockers:** no Docker (DB integration), no persistent staging/prod, empty
frontend toolchain.

---

## 16. Recommendations / Next Steps

1. **Commit the current work** to establish a baseline Git history.
2. **Housekeeping:** remove `opd copy`; drop the unused MySQL volume.
3. **Close Decision P0 packets** (owner) — unblocks auth, org/branch, RBAC, subscription, user.
4. **Re-verify on PostgreSQL** (Docker/Testcontainers) that the masters slice persists and
   Flyway V1–V8 applies; run the catalog test.
5. **Extend Document 04** with master endpoints, then add `GET /api/v1/diagnosis-masters`.
6. **Design a scalable test-context strategy** for DB-less vs DB-backed tests.
7. **Do not certify any module complete** based on table/route counts alone; each requires
   authorization, tenant isolation, audit and integration evidence per the Definition of Done.

---

## Appendix A — Authoritative documents

| # | Document | File |
| --- | --- | --- |
| 01 | Master Engineering Specification | `docs/01-Master-Engineering-Specification/...` |
| 02 | Database Specification (103 tables) | `docs/02-Database-Specification-103-Tables/...` |
| 03 | Backend Specification | `docs/03-Backend-Specification/...` |
| 04 | API Specification | `docs/04-API-Specification/...` |
| 05 | Frontend/UI Specification | `docs/05-Frontend-UI-Specification/...` |
| 06 | Business Workflow Specification | `docs/06-Business-Workflow-Specification/...` |
| 07 | Security & RBAC Specification | `docs/07-Security-RBAC-Specification/...` |
| 08 | Testing, DevOps & Production | `docs/08-Testing-Production-Specification/...` |

Decision/status records: `Database-Design-Decision-Register.md`,
`Database-Design-Approval-Packet.md`, `Database-Nullability-Matrix.md`,
`Database-and-Backend-Decision-Package.md`, `Database-Implementation-Status.md`,
`Database-V8-Deployment-Preflight.md`, `Database-Correction-Test-Hardening-Worklog.md`,
`Next-Phase-Worklog.md`, `P0-Owner-Approval-Packet.md`, `Project-Remaining-Work-Audit.md`,
`Master-Reference-Masters-Slice-Worklog.md`, this file.

---

## Appendix B — Verification commands

```powershell
# from D:\HMS-SaaS\backend
mvn -o test                       # 53 run, 3 skipped, 0 failures - BUILD SUCCESS
mvn -o -Dtest=MasterControllerWebTest test
```

Testcontainers-based `DatabaseFoundationIntegrationTests` requires Docker and was skipped in
this environment.
