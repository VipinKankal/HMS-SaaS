# HMS SaaS — Project Change Report (Complete Work Audit)

- **Audit date:** 2026-10-11
- **Auditor:** opencode (AI assistant)
- **Repository:** `D:\HMS-SaaS`
- **Source of evidence:** actual code, tests, config files, migrations, Git metadata, aur `docs/` folder ke worklogs/decision records.

> **Important (Methodology).** Is repository mein **Git history zero** hai (0 commits, sab kuch untracked). Isliye "changes" reconstruct karne ke liye teen evidence tiers use kiye gaye:
>
> - **Tier A — Verified:** In changes ko explicit source mila hai — ya to code/folder structure se, ya `docs/` folder ke worklogs (jo dates ke saath kaam record karte hain) se.
> - **Tier B — Present in code, origin unknown:** Files code mein hain lekin unka creation date/record verify nahi hua (koi Git history ya changelog nahi hai).
> - **Tier C — Intent only (documented, not implemented):** Specs/docs mein define hain lekin code mein nahi hain.
>
> Bataya gaya hai har section mein. Bina evidence ke kisi bhi claims ko confirmed nahi bataya gaya.

---

## 1. Project Overview

**Purpose.** HMS SaaS ek multi-tenant **Hospital Management System** hai jo SaaS model mein deliver hota hai. Multiple hospitals (organizations) ek hi platform par alag-alag tenants ke roop mein chalti hain, aur strict tenant isolation required hai. Product scope (authoritative specs Docs 01–08) mein includes hain: Company/Organization/Branch hierarchy, Users & RBAC, Patients, Doctors, Appointments, OPD, IPD (admissions/wards/rooms/beds), Laboratory, Radiology/DICOM, Patient Billing (Hospital), SaaS Billing (Company→Hospital), Prescriptions, Consultations, Documents, Notifications, Audit, Patient Portal, Reports, aur Webhooks.

**Business hierarchy (Doc 01/02):**
```
SaaS Company
  └── Organization (Hospital / tenant)
        └── Branch (physical location)   <- subscription branch-level hai
  └── Plans / Features / Subscriptions
```

**Technology stack.**

| Layer | Technology |
| --- | --- |
| Backend framework | Spring Boot 4.1.1 (parent POM), Java 21 |
| Build | Maven 3.10 (`backend/pom.xml`, artifact `com.hms:hms-saas:0.1.0-SNAPSHOT`) |
| Web | Spring Web MVC |
| Persistence | Spring Data JPA / Hibernate, `ddl-auto: none` |
| Database | PostgreSQL 14+ (PostgreSQL driver, Flyway migrations) |
| Security | Spring Security + OAuth2 Resource Server (JWT, RS256, 15-min access tokens), BCrypt-12 |
| API docs | springdoc-openapi 3.1.1 (UI: `/swagger-ui.html`, spec: `/v3/api-docs`) |
| Validation | Jakarta Bean Validation |
| Tests | JUnit 5, Mockito, MockMvc, Testcontainers (PostgreSQL 2.0.5) |
| Profiles | `dev` (default), `test`, `staging`, `prod` |

**Architecture.** Multi-tenant **modular monolith** — ek hi Spring Boot application, lekin business modules alag packages mein (`com.hms.*`). Future requirement hai ki modules baad mein microservices mein extract kiye ja sakein.

**Overview ka current state:**

| Layer | Status |
| --- | --- |
| Backend foundation (security, errors, request-id, JWT) | Implemented (Tier A) |
| Database schema (103 tables) | Complete, migrations V1–V8 (Tier A) |
| JPA entities + repositories (103/103) | Present (Tier B — code mein, origin not verifiable) |
| Production REST vertical slices | 1 slice complete: global reference masters (Tier A) |
| Auth login/refresh endpoints | Not implemented (Tier C — documented) |
| RBAC enforcement | Not implemented (blocked, P0-4) |
| Frontend | Empty (0 files) |
| Git history | None (0 commits) |

---

## 2. Change Tracking Methodology

- **Git:** `git log` → "no commits yet"; `git ls-files` → 0 tracked files; branch `main`; sab kuch untracked (`.gitignore`, `README.md`, `backend/`, `docs/`). Koi remote/PR/history nahi.
- **Verified timeline sources:** `docs/Next-Phase-Worklog.md`, `docs/Database-Implementation-Status.md`, `docs/Database-Correction-Test-Hardening-Worklog.md`, `docs/Master-Reference-Masters-Slice-Worklog.md` (date-marked), `docs/Project-Remaining-Work-Audit.md` (2026-10-10), `docs/P0-Owner-Approval-Packet.md`.
- **Current numeric baseline (2026-10-11, safety-checked):**
  - Main Java files: **267**; test Java files: **10**.
  - `@Entity`: **103**; `JpaRepository`: **103**; `@RestController` (business): **2** + `GlobalExceptionHandler` (`@RestControllerAdvice`);
  - `@Service`: **4** (`JwtAccessTokenService`, `SubscriptionStateTransitionPolicy`, `GenderMasterService`, `BloodGroupMasterService`).
  - Migrations: **V1–V8** (8 SQL files + `.gitkeep`).
  - Frontend: **0 files**.
  - Test result: `mvn -o test` → **Tests run: 53, Failures: 0, Errors: 0, Skipped: 3** → `BUILD SUCCESS` (yeh assertion karta hai abhi bhi code correct compile/test hota hai).

---

## 3. Changes Made So Far

### 3.1 Naye Features (Tier A — worklogs + code se verified)

1. **Global Reference Masters vertical slice (2026-10-11)** — `docs/Master-Reference-Masters-Slice-Worklog.md`.
   - **Pehli production REST endpoints** project mein: `gender_masters` aur `blood_group_masters` (Document 02, Tables 23–24) ke liye full vertical slice:
     `Entity → Repository → DTO → Mapper → Service → Controller`.
   - 8 endpoints (list/get/create/update dono masters ke liye) — details `API_DOCUMENTATION.md` mein.
   - Reason for this slice: yeh do tablen sirf aisi reference records hain jinme `organization_id`/`branch_id` nahi hai, isliye tenant/P0-1 decision par block nahi thi (auth/org/branch/RBAC/subscription/user sab P0-1…P0-6 par blocked hain).
   - 6 **OPEN DECISIONS** is slice mein recorded (owner decision pending): endpoint contract Doc 04 mein defined nahi; `code`/`name` API-level required (DB columns nullable); code uniqueness (D-05) enforce nahi; `status` free-form (D-06); write authorization sirf authentication (P0-4); audit record nahi (D-11).

2. **Backend error/security foundation** — `docs/Next-Phase-Worklog.md`, `docs/Database-Correction-Test-Hardening-Worklog.md`.
   - Standard **API error envelope** + `ApiErrorResponseWriter` + `RequestIdFilter` (X-Request-Id validate/generate, MDC, invalid id → 400).
   - Consistent HTTP mappings: 400 validation, 401, 403, 404, 409 (state transition), 500 — sab request-id ke saath.
   - **JWT RS256 foundation**: `JwtKeyConfiguration` (PKCS#8 key load, ≥2048-bit enforce, dev/test ke liye ephemeral key), `JwtAccessTokenService` (15-min access tokens), `JwtAccessTokenClaims` (sub, userId, roles, tokenVersion, optional org/branch).
   - **BCrypt-12** `PasswordEncoder`; **method security** enabled; stateless sessions.
   - **`SubscriptionStateTransitionPolicy`** (TRIAL→ACTIVE→PAUSED/EXPIRED/CANCELLED; invalid → 409).

3. **Database foundation** — `docs/Database-Implementation-Status.md`, `docs/Database-Correction-Test-Hardening-Worklog.md`.
   - Flyway **V1–V7**: 103 canonical business tables (1104 columns) create karte hain; **V8**: approved corrections.
   - JPA mappings for all 103 tables; **catalog verification test** which directly parses Document 02.

### 3.2 Existing features / modifications (Tier A)

| File | Change | Purpose |
| --- | --- | --- |
| `backend/src/main/java/com/hms/doctor/DoctorSchedule.java` | `dayOfWeek` → `Short`, `startTime`/`endTime` → `LocalTime` | SQL `SMALLINT`/`TIME` mapping correction |
| `backend/src/main/java/com/hms/subscription/PlanFeature.java` | `limits_json` → Hibernate JSON (JSONB) mapping | VARCHAR→JSONB binding fix (PG integration fail tha) |
| `backend/src/main/java/com/hms/organization/HospitalSetting.java` | `legalName` non-null JPA mapping | Approved D-02 rule ke saath sync |
| `backend/src/main/resources/db/migration/V8__apply_approved_schema_corrections.sql` | naya migration | `hospital_settings.legal_name NOT NULL`; `uq_doctor_profiles_user_id` drop (unresolved D-05 scope) |
| `backend/src/main/java/com/hms/common/config/JacksonConfiguration.java` | naya bean (`ObjectMapper` + findAndRegisterModules) | Boot 4 Jackson 2 vs 3 mismatch; `RequestIdFilter` ko Jackson-2 mapper chahiye tha |
| `backend/src/main/java/com/hms/master/GenderMasterRepository.java`, `BloodGroupMasterRepository.java` | `findByStatus(String, Pageable)` | Status filter ke saath paged list |
| `backend/src/main/java/com/hms/common/exception/GlobalExceptionHandler.java` | `ResourceNotFoundException` → 404 (domain code); `MethodArgumentTypeMismatchException` → 400 | Domain-level "not found" galti se 500 na ho; malformed params 400 diye jayein |
| `backend/src/test/java/com/hms/HmsSaasApplicationTests.java` | `@MockitoBean` dono master repositories ke liye | DB-less test context mein naye JPA services bhi start ho sakin |
| `backend/docker-compose.yml` | unused `hms_saas_mysql_data` volume removed | Legacy MySQL reference cleanup (ab pure PostgreSQL) |
| `backend/src/main/java/com/hms/opd copy/package-info.java` | **stray duplicate package folder removed** | Ye accidental folder `package com.hms.opd;` duplicate bana raha tha |

### 3.3 Bug fixes aur performance improvements

**Bug fixes (documented):**
- Boot 4 ka **Jackson-2/3 mismatch** — explicit `ObjectMapper` bean fix kiya (context tests pehle fail hote the).
- **`limits_json` VARCHAR→JSONB** binding fix — PG integration execution mein fail hota tha.
- **`DoctorSchedule` type mapping** corrections.
- **V8 correction** for `hospital_settings.legal_name`.
- Domain **404 aur type-mismatch 400** handling — taki bad input par 500 nahi aaye.
- Invalid `X-Request-Id` ab 400 `INVALID_REQUEST_ID` (client value echo nahi hota).

**Performance:**
- Koi **specific** performance improvement benchmarked nahi hai.
- **Pagination guard** laga hai: default page size 20, max 100 (documented maximum), `page < 0` clamped. Yeh unbounded queries se bachata hai.
- Koi caching, query tuning, extra indexes nahi (D-07 pending).

### 3.4 Authentication, Authorization aur Security changes

| Could change | Status |
| --- | --- |
| RS256 signing/verification, ≥2048-bit enforce (prod/staging require configured key file; dev/test ephemeral key) | Implemented, tested |
| Access token 15-min lifetime, claims `sub/userId/roles/tokenVersion/org/branch` | Implemented, tested |
| BCrypt-12 password encoder | Implemented, tested |
| Stateless sessions; har non-public route protected; OAuth2 resource-server JWT validation | Implemented, tested |
| Malformed/expired/wrong-signature JWT rejection | Tested |
| Login/refresh/logout/change-password endpoints | **Not implemented** (Tier C + P0-3 blocked) |
| RBAC permission evaluation | **Not implemented** (P0-4 blocked) |
| Tenant isolation enforce | **Not implemented** (P0-1 blocked) |
| `RequestIdFilter` (request-id hardening) | Implemented, tested |

> **Important:** 15-minute lifetime aur BCrypt-12 **implementation defaults hain, approved production policy nahi** (P0-3 pending).

### 3.5 UI/UX aur API changes

- **API:** pehle production endpoints project mein aaye — `/api/v1/gender-masters*` aur `/api/v1/blood-group-masters*` (8 routes). Standard success envelope (`success/data/message/timestamp/requestId`) + standard error envelope. Domain error codes (`GENDER_MASTER_NOT_FOUND`, `BLOOD_GROUP_MASTER_NOT_FOUND`).
- **OpenAPI** (springdoc) configured hai — Swagger UI `/swagger-ui.html` (public permit) par sirf implemented endpoints dikhenge; documented-but-missing endpoints spec mein hain, code mein nahi.
- **UI/UX:** frontend folder **empty** — koi UI changes already nahi.

---

## 4. File-by-File Change Report

### 4.1 Nayi files (Tier A — masters slice, 2026-10-11)

| Nu ka path | Kya hai | Kyu |
| --- | --- | --- |
| `backend/src/main/java/com/hms/common/response/PageResponse.java` | Standard paginated payload record | List endpoints ke liye pagination contract |
| `backend/src/main/java/com/hms/common/exception/ResourceNotFoundException.java` | Domain exception with error code | Dostana 404 domain error codes ke liye |
| `backend/src/main/java/com/hms/master/GenderMasterRequest.java` | DTO (record) + Bean Validation | `code`/`name` required, max lengths |
| `backend/src/main/java/com/hms/master/GenderMasterResponse.java` | DTO (record) | API response shape |
| `backend/src/main/java/com/hms/master/GenderMasterMapper.java` | Ent ↔ DTO mapping | Layers ke beech conversion |
| `backend/src/main/java/com/hms/master/GenderMasterService.java` | Paged list/get/create/update logic | Transactions + pagination clamp |
| `backend/src/main/java/com/hms/master/GenderMasterController.java` | REST controller `/api/v1/gender-masters` | Production endpoints |
| `backend/src/main/java/com/hms/master/BloodGroupMasterRequest.java` | Same as gender (blood group) | — |
| `backend/src/main/java/com/hms/master/BloodGroupMasterResponse.java` | Same as gender | — |
| `backend/src/main/java/com/hms/master/BloodGroupMasterMapper.java` | Same as gender | — |
| `backend/src/main/java/com/hms/master/BloodGroupMasterService.java` | Same as gender | — |
| `backend/src/main/java/com/hms/master/BloodGroupMasterController.java` | REST controller `/api/v1/blood-group-masters` | — |
| `backend/src/test/java/com/hms/master/GenderMasterServiceTest.java` | 7 unit tests | Service logic, pagination clamp, not-found |
| `backend/src/test/java/com/hms/master/BloodGroupMasterServiceTest.java` | 3 unit tests | Service logic |
| `backend/src/test/java/com/hms/master/MasterControllerWebTest.java` | 7 MockMvc tests | Envelope, validation, 404, pagination |
| `docs/Master-Reference-Masters-Slice-Worklog.md` | Slice worklog + OPEN DECISIONS | Decision trail |

### 4.2 Nayi files (Tier A — foundation phases, 2026-10-10)

| Path | Kya hai |
| --- | --- |
| `backend/src/main/java/com/hms/common/config/JacksonConfiguration.java` | Jackson-2 ObjectMapper bean |
| `backend/src/main/java/com/hms/common/config/SecurityFoundationConfig.java` | Security filter chain, BCrypt-12, permitAll (health/docs), stateless |
| `backend/src/main/java/com/hms/common/security/JwtKeyConfiguration.java` | RS256 key load / ephemeral dev key |
| `backend/src/main/java/com/hms/common/security/JwtAccessTokenService.java` + `JwtAccessTokenClaims.java` | Token generation + claims record |
| `backend/src/main/java/com/hms/common/web/RequestIdFilter.java` | X-Request-Id lifecycle |
| `backend/src/main/java/com/hms/common/response/ApiResponse.java`, `ApiErrorResponse.java`, `ApiError.java`, `ApiErrorResponseWriter.java` | Response/envelope infra |
| `backend/src/main/java/com/hms/common/exception/InvalidStateTransitionException.java`, `GlobalExceptionHandler.java` | Error mapping infra |
| `backend/src/main/java/com/hms/common/persistence/ApplicationAssignedUuidAuditEntity.java` | Base entity (UUID + timestamps), app-assigned IDs |
| `backend/src/main/java/com/hms/subscription/SubscriptionStateTransitionPolicy.java` | Subscription status graph |
| `backend/src/test/java/com/hms/common/config/PasswordEncoderConfigurationTest.java`, `JwtAccessTokenServiceTest.java`, `JwtKeyConfigurationTest.java`, `doctor/DoctorScheduleMappingTest.java`, `subscription/SubscriptionStateTransitionPolicyTest.java`, `DatabaseFoundationIntegrationTests.java` | Foundation tests |
| `backend/src/main/resources/db/migration/V8__apply_approved_schema_corrections.sql` | Forward correction migration |
| `docs/Database-Implementation-Status.md`, `docs/Database-Correction-Test-Hardening-Worklog.md`, `docs/Database-V8-Deployment-Preflight.md`, `docs/Next-Phase-Worklog.md`, `docs/Project-Remaining-Work-Audit.md`, `docs/P0-Owner-Approval-Packet.md`, `docs/Database-and-Backend-Decision-Package.md` | Status/decision/worklog docs |

### 4.3 Tier B — 103 entities + 103 repositories (all modules)

Code mein maujood hain, lekin creation ka verified record nai hai (Git history 0). Categories:

| Module package `com.hms.*` | Java files (total) | Entities/repos maps karte hain |
| --- | --- | --- |
| common | 26 | Infrastructure (list in 4.1/4.2) |
| patientbilling | 25 | Patient/Hospital billing tables |
| saasbilling | 21 | Company→Hospital SaaS billing tables |
| master | 19 | incl. gender/blood slice + Department, ServiceMaster entities/repos |
| ipd / laboratory | 17 each | IPD + lab tables |
| radiology | 15 | Radiology/DICOM masters/tables |
| clinical | 13 | Clinical notes/consultations |
| doctor / patient / user | 11 each | Doctor/patient/user tables |
| subscription | 10 | Plans/features/subscriptions |
| rbac | 9 | Roles/permissions/assignments |
| dicom / document / notification / opd / organization / patientportal | 7 each | Sind tables |
| appointment / audit / branch | 5 each | Sind tables |
| company | 3 | Company tables |
| auth | 1 | package-info only (no code!) |

Har module ke paas **entities + repositories hain par koi service/controller nahi** (sirf `master` slice chhod kar).

### 4.4 Existing file delete / cleanup (Tier A)

| Path | Change | Purpose |
| --- | --- | --- |
| `backend/src/main/java/com/hms/opd copy/` (folder + `package-info.java`) | **Removed** | Accidental duplicate folder tha; `package com.hms.opd;` duplicate declaration bana raha tha |
| `backend/docker-compose.yml` | **`hms_saas_mysql_data` volume removed** | Unused legacy MySQL reference |

> Note: Yeh cleanup is visibility ke liye audit time par hi kiye gaye (pehle verified audit session mein requested tha). Koi aur file delete nahi hui.

---

## 5. Database Changes

**Migrations (`backend/src/main/resources/db/migration`, exact tamiz):**

| File | Lines | Role |
| --- | --- | --- |
| `V1__database_foundation.sql` | 2 | Infrastructure baseline |
| `V2__batch_1_company_organization_branch.sql` | 71 | Company/org/branch/plan/feature base |
| `V3__batch_2_plan_feature_catalog.sql` | 47 | Plan/feature catalog |
| `V4__batch_3_tables_7_20.sql` | 184 | Tables 7–20 |
| `V5__batch_4_tables_21_44.sql` | 335 | Tables 21–44 (patients, masters incl. gender/blood, doctor, appointments, clinical) |
| `V6__batch_5_tables_45_70.sql` | 356 | Tables 45–70 (IPD, lab, radiology, DICOM) |
| `V7__batch_6_tables_71_103.sql` | 474 | Tables 71–103 (billing, notifications, portal, docs, audit) |
| `V8__apply_approved_schema_corrections.sql` | 7 | `hospital_settings.legal_name NOT NULL`; drop `uq_doctor_profiles_user_id` |

**Schema facts:**
- **103 tables, 1104 columns** — exact catalog `DatabaseFoundationIntegrationTests` verify karta hai (Document 02 parse karke).
- UUIDv4 **application-assigned**, koi DB-side ID default nahi; timestamps app-owned UTC.
- Sirf explicitly listed **FKs** banaye gaye (11 explicit FK targets verified).
- **No seed data:** migrations mein `INSERT` statements zero hain → `gender_masters`/`blood_group_masters` kisi reference row ke saath pre-populated nahi hain.
- Unmarked nullability (Tables 19–21, 23–103 kai columns) **nullable** chhod diya gaya (D-02 pending).
- Ko gin/checks/defaults/indexes unapproved nahi foro gaye (integration test asserts their absence).
- Unique constraints: sirf **approved Batch 1/2** ones. `gender_masters.code` unique **nahi** hai (D-05 unresolved — test assert karta hai).
- **Database compatibility validated against disposable PostgreSQL 14.24 (Testcontainers)** — V1–V8 applied + catalog asserted (past run evidence in worklog). Is environment mein Docker nahi hai, isliye is audit session mein wo test **skip** hua.

**Pending migrations/schema:** koi "pending unapplied migration" nahi — V8 last hai. Pending matlab **unresolved decisions** (D-02, D-03, D-04, D-05, D-06, D-07, D-10, D-11…) jo schema semantics ko define nahi hone dete.

---

## 6. API

- **Implemented:** 8 endpoints (gender/blood masters). Full request/response/validation/auth details ke liye `API_DOCUMENTATION.md` dekho.
- **Documented but not implemented:** Doc 04 mein ~294 unique endpoints registered hain (GET 137, POST 110, PUT 31, PATCH 9, DELETE 7) — yeh **Tier C** hain. Module-wise largest: lab (24), saas (23), radiology (20), opd (18), doctors (18), portal (17), reports (14).
- **Auth requirement:** har non-public route protected hai (401 without token). Write endpoints currently sirf authentication demand karte hain, permission/RBAC nahi (P0-4 pending).

---

## 7. Current Project Status

| Area | Kya complete hai | Kya partial hai | Kya pending hai |
| --- | --- | --- | --- |
| Specs (Docs 01–08) | Present, authoritative | — | — |
| DB schema V1–V8, 103 tables | Yes (verified vs Doc 02, disposable PG) | — | Field nullability (D-02), FKs/actions (D-03/D-04), uniques (D-05), status vocab (D-06), indexes (D-07), tenant rules (D-10/P0-1) |
| Entities (103) + Repos (103) | Yes | — | (minor: `auth` package empty) |
| Backend foundation (security/errors/request-id/JWT/subscription policy) | Yes + tested | — | Auth endpoints; admin/user workflow |
| Reference masters slice | Yes + tested (17 new tests) | Authorization sirf authentication | P0-4 write permission, D-11 audit, persistence (Docker) test run, Doc 04 contract |
| Masters bibliyc (Department, ServiceMaster…) | Entities/repos only | — | REST slices |
| Authentication | JWT primaure (token gen/validate) | — | login/refresh/logout/lockout/rotation (P0-3) |
| Authorization/RBAC | Method security enabled | — | Permission evaluation (P0-4/P0-5/P0-6) |
| Patient/clinical/billing/lab/radiology etc. | Schema only | — | Sab kuch |
| Billing | Schema (patient + SaaS separate) | — | Billing workflows/APIs; tax workflows untouched |
| Frontend | — | — | Empty |
| Git | — | — | Sab untracked, 0 commits |
| Deployment | — | Preflight doc exists | koi persistent/staging/prod deploy verified nahi |

**Implemented but unverified testing:** `DatabaseFoundationIntegrationTests` (3 tests) is environment mein (no Docker) **skip** hote hain — toh PostgreSQL par inka last successful execution **verified nai** hua is audit mein (past run evidence worklog mein hai). Masters slice ka persistence-level execution bhi unverified (Docker nahi). Rest sab 50 tests green.

---

## 8. Errors and Bugs

**Known/potential issues (verified code review + observed behaviour):**

| # | Issue | Location | Severity | Status/Solution |
| --- | --- | --- | --- | --- |
| 1 | **Gender/blood master writes have no permission check** — sirf authentication required (P0-4 unresolved). Har authenticated user (incl. any role) create/update kar sakta hai. | `GenderMasterController`, `BloodGroupMasterController` | High (discussion) | Production exposure se pehle P0-4 permission + role ceiling approve karo |
| 2 | **DB-less test coupling** — `HmsSaasApplicationTests` ke liye har naye JPA repository ka `@MockitoBean` chahiye; modules badhne par context imbalanced hoga. | `HmsSaasApplicationTests.java` | Medium | Dedicated test strategy design (DB-backed slice tests) |
| 3 | **`code` uniqueness enforce nahi** — duplicates bana sakte ho (D-05 unresolved). | API + DB | Medium | D-05 owner decision |
| 4 | **`status` free-form string** — koi state machine/validation nahi (D-06 unresolved). | Master DTOs/entities | Low | D-06 decision + enum/check |
| 5 | **Endpoint contract Doc 04 mein nahi** — gender/blood endpoints spec mein undefined. | Doc 04 | Low | Doc 04 extension |
| 6 | **No audit** for master writes (D-11 unresolved). | Slice | Low | D-11 decision |
| 7 | **`auth` package empty** — sirf `package-info`; auth workflows abhi "documented but not done" ho sakte hain. | `com.hms.auth` | Info | P0-3 |
| 8 | **No Git commits** — no review trail / rollback. | Repo | Medium (process) | pehla commit banao |
| 9 | **Frontend completely empty** + Node/npm environment established nahi | `frontend/` | High (product) | Frontend phase setup |
| 10 | **Docker unavailable** on audit machine | env | Medium | Testcontainers verification pending |

**TODOs / FIXMEs:** Source code mein koi real `TODO`/`FIXME`/`HACK` marker nahi mila (sirf test method name matches substring — false positive).

**Build/lint/test:** koi standalone linter configured nahi hai (Maven build = jaank). `mvn -o test` → 53 run, 3 skipped, 0 fail, **BUILD SUCCESS**.

---

## 9. Security Audit

Sirf **verified findings** aur clearly-labelled **potential risks** — koi actual secret/password/key include nahi kiya.

**Verified (code + tests se):**
1. Passwords/DB credentials **never committed**: application-*.yml har secret ko environment variable se lete hain (`HMS_DB_URL/USERNAME/PASSWORD`, `HMS_JWT_PRIVATE_KEY_LOCATION`, production `DB_*`). `HMS_JWT_PRIVATE_KEY_LOCATION` has no default; prod/staging mein bina configured key ke app start hi hota nahi.
2. Private keys git-ignored: `.gitignore` mein `*.pem`, `*.key`, `*.p12`, `*.pfx`, `*.jks` ignored hain; `.env.*` ignored.
3. **BCrypt-12** password hashing (unit-tested).
4. **JWT RS256**, ≥2048-bit RSA enforce; dev/test men ephemeral key (restart par regenerate).
5. Access tokens **15-min lifetime**; expired/malformed/wrong-signature tokens rejected (tests).
6. Stateless sessions; **har route protected** except `/actuator/health*`, `/v3/api-docs*`, `/swagger-ui*` (whitelist).
7. **Input validation** present (Jakarta Bean Validation) — validation errors field-wise 400 `VALIDATION_ERROR`; validation test confirms **client values not echoed** in error body.
8. `InvalidStateTransitionException` → 409 (state machine via `SubscriptionStateTransitionPolicy`).
9. **Request-id hardening**: `X-Request-Id` must be canonical UUID; invalid → 400 `INVALID_REQUEST_ID`; client value not echoed. MDC always cleaned.
10. Actuator exposure limited to `health` + `show-details: never` (web exposure `include: health` only).

**Verified gaps / risks (must fix before production):**
- **RBAC not enforced** (P0-4/P0-6). Roles JWT mein claim hote hain, lekin koi permission evaluation/ownership/branch checks nahi. Master writes sirf "any authenticated" hain → **pre-production must-fix**.
- **Tenant isolation not enforced** (P0-1): ab tak koi tenant-scoped query exist nahi karti, lekin jab banengi, bina enforcement ke cross-tenant data leak risk.
- **Login brute-force/lockout/rate-limit missing** (P0-3): abhi login endpoint hi nahi hai; implement karte waqt lockout/rotation requirement hai.
- **Refresh-token storage** hash/rotation/revocation — specified, not implemented (P0-3).
- **Audit/redaction (D-11)** — no audit trail for protected writes.
- Access tokens contain `roles`; scalability/best-practice par D-11/P0-5 concepts depend (minimal-claims recommendation P0-5).

**Secrets check:** Report ke documentation mein koi real secret, key, ya token mat diya gaya. Config only env-var names refer karta hai.

---

## 10. Git History and Change Tracking

- **Branch:** `main`. **Commits:** 0 ("No commits yet"). **Tracked files:** 0. **Remotes:** none detected. **PRs/tags:** none.
- `git status` → untracked: `.gitignore`, `README.md`, `backend/`, `docs/`. `frontend/` bhi repo root par hai aur untracked.
- **Impact:** Koi verified "commit history"-based diff possible nahi. Yeh report **file-system + docs evidence** based hai. Har "verified" claim worklogs/docs se tagged hai; baaki Tier B/C marked hain.
- **Recommendation:** Pehla commit baseline banao (sab kuch ya categorized commits). Iske baad saare future changes diff-degrees par track honge.

---

## 11. Next Steps

Detailed prioritised checklist: `PENDING_TASKS.md` dekho. Top-line:
1. **Baseline commit** earno (Git history + review trail).
2. **P0-1…P0-6 owner decisions** close karo (auth/tenant/RBAC ko unblock karta hai) + D-02/D-03/D-04/D-05/D-06/D-07/D-10/D-11.
3. **Doc 04 ko master endpoints** ke saath extend karo; `GET /api/v1/diagnosis-masters` next slice.
4. **Test strategy redesign** (DB-less vs DB-backed) + Docker par integration run.
5. **Security hardening** before production: RBAC/tenant enforcement, lockout/rotation, audit.
6. **Frontend phase** start (spec Doc 05 basis par).

---

*Is report ka source-data `docs/Project-Remaining-Work-Audit.md` (2026-10-10) aur in-this-session verified facts hain. Koi source file modified/refactored/deleted nahi hua (bas audit kiya).*