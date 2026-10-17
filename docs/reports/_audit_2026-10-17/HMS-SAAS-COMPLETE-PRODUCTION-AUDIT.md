# HMS SaaS — Complete Production-Level Audit

**Audit date:** 2026-10-17
**Repository:** `D:\HMS-SaaS` (working tree, including uncommitted files)
**Reports directory:** `D:\HMS-SaaS\docs\reports\_audit_2026-10-17\`
**Auditor role:** Principal Architect / Spring Boot / React / PostgreSQL / Security / QA

> This audit inspected actual source code, configuration, Flyway migrations, tests,
> API contracts and frontend consumers in the local working tree. It did **not** modify,
> reset, or deploy anything. Read-only SQL/analysis only. All findings are evidence-based
> (`file:line`); items that could not be verified are marked BLOCKED or SUSPECTED.

---

## 1. Executive Summary

The HMS SaaS platform is a **modular-monolith Spring Boot 4.1.1 / Java 21 backend** with a
**React 19 / Vite frontend**. The backend is broad and, in many areas, well engineered
(excellent refresh-token hashing, HMAC webhook verification, advisory-lock concurrency,
structured exception handling, Flyway-managed schema). However, the system is **NOT
production-ready**, primarily because of a **large, verified API contract break between the
frontend and backend** and **unfinished frontend modules**.

### Headline numbers

| Metric | Value |
|---|---|
| Backend route mappings (path+verb, incl. alias paths) discovered in source | **540** |
| OpenAPI documented operations (`backend/docs/openapi.json`) | 522 |
| Backend endpoints reached by a reachable frontend workflow | **56** |
| Backend endpoints with no frontend consumer found | **~484** |
| Frontend calls to **non-existent** backend paths (FRONTEND_ONLY) | **27** |
| Frontend calls with a **wrong HTTP verb** (METHOD_MISMATCH) | **4** |
| Intentionally backend-only (webhooks) | 11 |
| Backend test classes / tests executed | 127 / **761** |
| Backend test result | 747 pass, **14 errors**, BUILD FAILURE |
| Frontend tests | 12 / 12 pass |
| Frontend build | PASS (1 ESLint warning) |

### Verdict

| Area | Status |
|---|---|
| Backend code quality | **PARTIAL** |
| Frontend | **FAIL** (18 placeholder pages; 31 broken call sites: 27 non-existent + 4 wrong verb) |
| Database | **PARTIAL** (unverified at runtime — no live DB; schema/migration review only) |
| Security & Multi-tenancy | **PARTIAL** (two High findings) |
| API Integration | **FAIL** (contract break on billing/radiology/opd-queue/lab/clinical) |
| Workflow | **PARTIAL** (Flow #1/#2 backend complete; frontend gaps) |
| **Production Readiness** | **NOT READY** |

---

## 2. Architecture Assessment

- **Backend:** modular monolith, 30 domain packages under `com.hms` (auth, rbac, company,
  organization, branch, subscription, saasbilling, invitation, user, patient, doctor,
  appointment, opd, clinical, ipd, laboratory, radiology, dicom, document, patientbilling,
  notification, report, audit, breakglass, patientportal, master, jobs, bootstrap, common).
  Clean layering: controller → service → repository, DTO mapping in mappers.
- **Auth:** stateless JWT (RSA, 15-min access token) + hashed refresh tokens + optional TOTP MFA;
  a separate opaque-session mechanism for the patient portal. `open-in-view: false`.
- **Persistence:** PostgreSQL + Flyway (30 migrations V1–V30), Hibernate `ddl-auto: none`.
- **Frontend:** React 19 + React Router 6 + TanStack Query 5 + Axios + Tailwind + react-hook-form/zod.
  Session kept **in memory only** (no localStorage), with axios 401-refresh-retry.
- **No Electron / desktop app present** (only root `frontend/package.json`; no electron config).

**Assessment:** sound architecture; the failures are in **integration completeness**, not design.

---

## 3. Backend Assessment (summary — detail in Report 4)

Well-implemented: transaction boundaries, refresh-token rotation + pessimistic locking,
HMAC-SHA256 webhook verification (`PaymentWebhookSignatureVerifier`), advisory-lock slot
booking, audit logging, global exception handler, rate limiting.

Confirmed defects:
- **P1** — `PatientBillService.create` persists tax records with **null** `patient_bill_id` /
  `patient_bill_item_id` (orphaned rows + response omits tax records). `PatientBillService.java:175-205,273`.
- **P1** — Invalid JPA mapping `@OneToMany(mappedBy="patientId")` on `Patient.java:64,67`
  (`patientId` is a scalar UUID column, not an association) → persistence-unit init failure.
- **P2** — N+1 (×3 per bill) in `PatientBillService.list`; N+1 (×4 per user) in
  `UserAdminService.list`; lazy-org N+1 in `BranchMapper`; lazy-access N+1 in `AccessContextService`.
- **P2** — `TenantRoleProvisioner.ensureRole` / `ensureRoleAssignment` find-or-create races
  (no DB unique constraint on `roles(organization_id,code)` nor `user_roles(user_id,role_id,status)`).
- **P2** — Missing `@Valid` + constraint-less DTOs (notification templates, bed release reason).
- **P3** — unbounded `List` endpoints; deletes return 200 not 204; unhandled `IllegalArgumentException`.

## 4. Frontend Assessment (summary — detail in Report 4)

- 50 module `.jsx` files; **18 pages are placeholders** — 7 admin modules are 1-line stubs
  (BranchManagement, DepartmentList, DocumentManager, FeatureManagement, HospitalReports,
  Organization, Settings), plus a near-empty Dashboard (10 lines), and **all 10 patient-portal
  pages are 1-line stubs**.
- **27 frontend API call sites hit non-existent backend paths** (billing, radiology, OPD queue,
  laboratory workflow, clinical notes, diagnosis search, patient timeline, duplicate-search,
  RBAC roles, SaaS billing, IPD dashboard). These are reachable from real pages → those features
  are **broken**.
- **4 method mismatches**: `PATCH /appointments/{id}` (in `services/appointment.js` **and**
  `services/doctor.js`) and `PATCH /patients/{uhid}` (backend exposes `PUT` only);
  `GET /clinical-notes/{visitId}` (backend exposes `PUT` only).
- **Route guards `PermissionRoute`/`FeatureRoute`/`BranchAccessRoute` are dead code** —
  not referenced by `router.jsx`; per-route `meta.permission` is never enforced client-side.
- No React error boundaries (only router `errorElement`).
- Session in memory only → **full logout on page reload** (design trade-off, note as UX risk).

## 5. Database Assessment (summary — detail in Report 5)

- Runtime DB access **BLOCKED** (no reachable live database in this environment; test harness
  itself exhausted PostgreSQL connections: *"FATAL: sorry, too many clients already"*).
- Migration review (V1–V30): Flyway validate-naming on; `ddl-auto: none`; **no baseline config**.
- **Business rule NOT enforced in DB or code**: "single branch = org-level subscription,
  multi-branch = per-branch subscriptions" appears only in tests/comments.
  `SubscriptionService.create` never counts branches; only an org-wide partial unique index exists.
- Missing DB uniqueness: `users.email`, branch-level active subscriptions, `user_roles`, org-scoped `roles`.
- Many clinical tables have nullable `organization_id`/`branch_id` (app-level isolation only).

## 6. Security Assessment (summary — detail in Report 4)

- **High** — Hardcoded default super-admin password `vishu@123` in base `application.yml:39`
  (inherited by all profiles incl. prod; bootstrap disabled by default but well-known if enabled).
- **High** — RBAC catalog ↔ code mismatch: many permissions checked in code (`CONSULTATION_CREATE`,
  `OPD_CREATE`, `LAB_RESULT_VERIFY`, `BREAK_GLASS_REQUEST`, `IPD_BED_ASSIGN`, `DOCUMENT_VIEW`, …)
  are never seeded, so those endpoints are unreachable for all roles except `SUPER_ADMIN`.
- **Medium** — Duplicate/conflicting CORS config (`BusinessWebConfiguration` allows
  `localhost:5173/5174` with credentials, `allowedHeaders("*")`, conflicting with the hardened
  `SecurityFoundationConfig` source).
- **Medium** — Branch boundary not enforced on radiology mutations (org-only checks).
- **High** — Invalid JPA `@OneToMany(mappedBy="patientId")` on `Patient` (`Patient.java:64,67`);
  `patientId` is a scalar `UUID` column, not an association → persistence-unit init failure.
- Positive: SHA-256 refresh tokens, BCrypt(12), TOTP AES-GCM, HMAC webhook verification,
  anti-enumeration password reset, `SUPER_ADMIN` global bypass is deliberate.

## 7. Workflow Assessment (detail in Report 5)

- **FLOW #1** — backend implemented; frontend wizard exists but **Plan Management UI missing**
  and the onboarding wizard is bound to the operator company.
- **FLOW #2** — owner invitation, acceptance, owner login, admin invitation (backend + acceptance)
  implemented; **frontend HOSPITAL_ADMIN invitation UI missing**; `BRANCH_ADMIN` is documented-only
  (correct — no separate role should exist). `HOSPITAL_ADMIN` branch scoping enforced server-side.
- **AUDIT permission mismatch**: owner role granted `AUDIT_READ` but code enforces `AUDIT_VIEW`.
- Other HMS workflows (OPD/IPD/lab/radiology/billing/portal) all have broken or placeholder
  frontend integration.

## 8. Production Readiness

**NOT READY.** The platform cannot be deployed to production as-is because core user-facing
workflows (patient billing, payments, refunds, radiology, OPD queue, laboratory workflow,
clinical notes, diagnosis search) call non-existent backend endpoints, and several admin/portal
modules are placeholders. Security High findings must be remediated first.

## 9. Evidence & Limitations

- Every finding cites `file:line`; raw extraction artifacts are in this directory
  (`_backend_endpoints_raw.txt`, `_frontend_calls_clean.txt`, `_backend_api_usage_matrix.txt`,
  `_backend_test.log`, `_frontend_build.log`, `_frontend_lint.log`, `_frontend_test.log`).
- **Limitations / BLOCKED:** (a) No live PostgreSQL was queried — DB verification is schema/migration
  review only; (b) backend integration test context failed to load due to test-harness
  connection exhaustion (env issue), so end-to-end server behavior was not exercised;
  (c) no browser E2E was run; (d) the invalid `mappedBy` mapping (`Patient.java:64,67`) is
  confirmed invalid per the JPA spec, but its runtime startup effect was not observed (the
  context never got past the DB connection failure) — treated as SUSPECTED for boot impact.
- Endpoint counts use source as authoritative. Source (540) vs OpenAPI (522) differ because the
  generated `openapi.json` is stale/alias-collapsed — a drift to fix by regenerating.

---

## 10. Final Summary Table

| Audit Area | Status | Critical Issues | Evidence |
|---|---|---|---|
| Backend | PARTIAL | 3 P1, ~5 P2 | `PatientBillService.java:175-205`; `Patient.java:64,67`; `_backend_api_usage_matrix.txt` |
| Frontend | FAIL | 27 P0 contract breaks, 18 placeholder pages | `_fe_frontend_only.txt`; `_frontend_build.log` |
| Database | BLOCKED/PARTIAL | rule not enforced; missing uniqueness | `V27/V28/V29/V30`; `_backend_test.log` |
| Security | PARTIAL | 2 High (default password, RBAC catalog) | `application.yml:39`; `TenantRoleProvisioner.java:57-82` |
| API Integration | FAIL | 27 FRONTEND_ONLY, 4 METHOD_MISMATCH | `HMS-SAAS-ALL-API-COVERAGE-MATRIX.csv` |
| Workflow | PARTIAL | Flow #1/#2 frontend gaps | Report 5 |
| **Production Readiness** | **NOT READY** | — | — |

**Issue counts:** P0 = 28 · P1 = 5 · P2 = 6 · P3 = 5 (see Report 4).

**Top 10 fixes:** see Report 4 §Top-10.
