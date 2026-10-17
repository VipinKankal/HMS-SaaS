# HMS SaaS — Database & Workflow Audit

**Audit date:** 2026-10-17
**Database engine:** PostgreSQL (Hibernate `ddl-auto: none`, Flyway-managed schema)
**Runtime verification:** **BLOCKED** — no live database was reachable in the audit environment.
The backend integration harness itself failed to connect (`FATAL: sorry, too many clients
already`). All database findings below are from **migration/SQL and entity review**, not from a
running database. Items marked VERIFY MUST be confirmed against a real instance.

---

# PART A — DATABASE AUDIT

## A.1 Methodology

- Reviewed all 30 Flyway migrations `V1..V30` under `backend/src/main/resources/db/migration/`.
- Cross-checked constraints against JPA entities and business rules.
- Did **not** execute DDL/DML against any database; **no data was modified**.

## A.2 Migration inventory

| Count | Files | Notes |
|---|---|---|
| 30 | `V1__database_foundation.sql` .. `V30__flow2_invitation_acceptance_and_staff_scoping.sql` | Sequential, no gaps |

Migration configuration (`application.yml:21-24`):
```yaml
flyway:
  enabled: true
  locations: classpath:db/migration
  validate-migration-naming: true
```
- `ddl-auto: none` (correct for prod).
- **No `flyway.baseline-on-migrate`** configured. FIN-VERIFY: migrating an existing non-empty
  schema without a baseline will fail.

Profiles: `application-dev.yml`, `application-staging.yml`, `application-prod.yml`,
`application-test.yml`. `application-test.yml` **excludes** `DataSourceAutoConfiguration`,
`HibernateJpaAutoConfiguration` and `FlywayAutoConfiguration` — so unit tests run without a DB;
integration tests must supply their own (Testcontainers) datasource.

## A.3 Findings

### DB-1 (P2) — Business rule "single branch ⇒ org-level subscription, multi-branch ⇒ per-branch" NOT enforced

**Evidence:**
- `V28__subscription_organization_scope.sql` allows `subscriptions.branch_id` to be NULL and
  creates only a partial unique index for the org-wide case:
  `uq_subscriptions_organization_active_scope ON subscriptions(organization_id) WHERE branch_id IS NULL AND status IN ('TRIAL','ACTIVE')`.
- `SubscriptionService.create` (`SubscriptionService.java:84-123`) accepts `branchId == null`
  (org-wide) regardless of the organization's branch count and **never counts branches**.
- There is **no unique index** preventing multiple live per-branch subscriptions for the same
  branch, and no check linking branch count to subscription scope.

**Impact:** a hospital with many branches can hold a single org-wide subscription (under-billing /
over-entitlement), or a single-branch hospital can hold per-branch subscriptions. Entitlement
enforcement (`SubscriptionFeatureService.isFeatureEnabled`, line 56-78) falls back from a branch
subscription to an org-wide one, masking the inconsistency.

**Fix:** enforce in `SubscriptionService.create` (count active branches → reject org-wide when >1,
reject branch-level when ==1) **and** add DB constraints:
`UNIQUE (organization_id, branch_id) WHERE branch_id IS NOT NULL AND status IN ('TRIAL','ACTIVE')`.
**VERIFY:** seed 2 branches, attempt org-wide subscription → expect rejection.

### DB-2 (P2) — Missing uniqueness on `users.email`

**Evidence:** `V4` defines `email VARCHAR(255) NOT NULL` on `users`; a search across all
migrations found **no UNIQUE constraint or index on `users.email`** (only
`uq_user_credentials_user_id`). Login/reset resolve a user by email.

**Impact:** duplicate user accounts for the same email; ambiguous login / password-reset.
FIN-VERIFY whether global uniqueness is intended (vs per-company). If global, add
`CREATE UNIQUE INDEX uq_users_email ON users(lower(email));` (functional, case-insensitive).

### DB-3 (P2) — Missing uniqueness on `roles(organization_id, code)` and `user_roles(user_id, role_id, status)`

**Evidence:**
- `roles`: only `uq_roles_company_global_code` (`V27`) exists (company-global roles). No index for
  org-scoped roles → `TenantRoleProvisioner.ensureRole` find-or-create can duplicate.
- `user_roles` (`V4`): only `pk_user_roles` on `id`. No unique on `(user_id, role_id)` →
  `ensureRoleAssignment` find-or-create can duplicate assignments. (`user_branches` *does* have
  `uq_user_branches_user_id_branch_id`, so the omission is inconsistent.)

**Fix:** add the two unique indexes; make the provisioner handle `DataIntegrityViolationException`.
**VERIFY:** concurrent invite-accept creates exactly one role/assignment.

### DB-4 (P2) — Tenant isolation relies on application code; many `organization_id`/`branch_id` columns are nullable

**Evidence:** `V7__batch_6_tables_71_103.sql` and clinical tables declare `organization_id UUID`
(no `NOT NULL`). Cross-tenant integrity depends on service-layer checks (RLS not enabled).

**Impact:** a service-layer bug becomes a cross-tenant data leak; there is no defense-in-depth at
the DB layer. **Fix:** add `NOT NULL` where the domain requires it and consider PostgreSQL
Row-Level Security keyed on the tenant context.

### DB-5 (P3) — Entity/schema drift was detected and patched reactively

**Evidence:** `V24__align_entity_schema_drift.sql` adds columns the entities already mapped
(`patient_payment_transactions.reference_number`, `radiology_studies.*`, `user_mfa.version`) and
notes integration tests were previously skipped. `V8` drops `uq_doctor_profiles_user_id`.

**Impact:** schema/entity drift is a recurring integration risk (that's why `ddl-auto: validate`
aborts). **Fix:** keep the contract test that boots the context with `validate` in CI (once the
harness DB is stable).

### DB-6 (P3) — Append-only audit and idempotency infra present (positive)

`V11__append_only_audit.sql`, `V13__payment_callback_uniqueness.sql`,
`V14__durable_idempotency.sql`, `V16__pacs_uid_uniqueness.sql` show good foundations
(unique payment references, idempotency keys, DICOM UID uniqueness). No action.

## A.4 Constraint coverage summary

| Relationship | Unique constraint? |
|---|---|
| `companies.code` | ✅ `uq_companies_code` |
| `organizations(company_id, code)` | ✅ |
| `branches(organization_id, code)` | ✅ |
| `plans(company_id, code)` / `features.code` | ✅ |
| `user_credentials.user_id` | ✅ |
| `user_branches(user_id, branch_id)` | ✅ |
| `patients(organization_id, uhid)` | ✅ |
| `roles(organization_id, code)` | ❌ **missing** |
| `user_roles(user_id, role_id)` | ❌ **missing** |
| `users.email` | ❌ **missing** |
| `subscriptions(organization_id, branch_id)` per-branch active | ❌ **missing** |
| `roles(company_id, code)` global | ✅ `uq_roles_company_global_code` |

---

# PART B — WORKFLOW AUDIT

## B.1 FLOW #1 — Platform onboarding (Company → Plan → Hospital Owner invitation)

**Backend:** implemented and (per the added flow tests) exercised end-to-end.
`CompanyController`, `PlanController`, `HospitalOwnerInvitationController`
(`POST /api/v1/invitations`, `GET /api/v1/invitations/validate`, `POST /api/v1/invitations/accept`,
`POST /api/v1/invitations/{id}/revoke`, `GET /api/v1/invitations`), plus
`V29__hospital_owner_invitations.sql` (token hash, expiry, status) and the owner email template.

**Frontend:** `modules/HospitalOnboarding.jsx` exists; `services/invitation.js` wires create/list/
revoke/validate/accept (all USED_AND_CONNECTED — see matrix). The owner invitation-accept page is
`modules/auth/AcceptInvitation.jsx`.

**Gaps:**
- **Plan Management UI is missing** (no module found for plan CRUD even though `PlanController`
  CRUD is connected via `services/plan.js`; list/create/edit screens are absent).
- Onboarding wizard is bound to the **operator company** context; ensure the platform operator
  (SUPER_ADMIN / COMPANY_ADMIN) scope is used, not a tenant scope.

**Status:** backend ✅ / frontend ⚠️ PARTIAL.

## B.2 FLOW #2 — Hospital Owner → Branch → Admin invitation → Staff accounts

**Backend:** implemented.
- Owner accepts invitation (`POST /api/v1/invitations/accept`), gets `HOSPITAL_OWNER`
  (`TenantRoleProvisioner.HOSPITAL_OWNER`, catalog at lines 58-61).
- Owner creates branches (`BranchController`, all connected via `services/branch.js`).
- Owner invites a hospital administrator to a **specific branch** —
  `V30` adds `hospital_owner_invitations.branch_id` (FK, `ON DELETE RESTRICT`) so the accepting
  admin is scoped to that branch; `HOSPITAL_ADMIN` catalog at lines 62-65.
- Admin/staff accounts via `UserController` + `UserRoleController`; role assignment via
  `UserRoleService.assign/remove` guarded by `ROLE_ASSIGN`/`ROLE_REMOVE`.
- `HOSPITAL_ADMIN` branch scoping is enforced server-side (branch_id on invitation and on
  `user_roles`/`user_branches`).

**Frontend:**
- Owner path present: `AcceptInvitation.jsx` + `services/invitation.js`.
- **HOSPITAL_ADMIN invitation UI is missing** — there is no admin-invite screen in the frontend,
  even though the backend endpoint and V30 template exist. Admins cannot be invited through the UI.

**Role semantics (correct):** `BRANCH_ADMIN` is a documented concept only; no separate role should
exist (`TenantRoleProvisioner` has HOSPITAL_OWNER and HOSPITAL_ADMIN; staff roles are
DOCTOR/RECEPTIONIST/LAB_TECHNICIAN/RADIOLOGIST/ACCOUNTANT). No defect.

**Cross-cutting defect:** see **P1-1 (Report 4)** — `HOSPITAL_OWNER` is granted `AUDIT_READ` but
audit enforces `AUDIT_VIEW`; and several staff/clinical permissions are never seeded, so owner and
staff workflows fail with 403 for everything except SUPER_ADMIN.

**Status:** backend ✅ / frontend ⚠️ PARTIAL (missing admin-invite UI).

## B.3 Other HMS workflows (OPD, IPD, Lab, Radiology, Patient billing, Portal)

| Workflow | Backend | Frontend | Verdict |
|---|---|---|---|
| Registration / appointments | ✅ | ✅ connected (appointments GET/POST) — but `PATCH` used vs `PUT` | ⚠️ |
| OPD queue / consultation / clinical notes | ✅ (`OpdQueueController`, `OpdVisitController`, `ClinicalNoteController`, `ConsultationController`) | ❌ calls `/opd-queue`, `/clinical-notes/*`, `/diagnoses/search` (non-existent) | ✗ broken |
| Laboratory | ✅ (`LabOrder`/`LabSample`/`LabResult`/`LabReport`) | ❌ calls `/lab-orders/*/...` (non-existent) | ✗ broken |
| Radiology | ✅ (`RadiologyOrder`/`Study`/`Report`) | ❌ calls `/radiology-orders/*` (non-existent) | ✗ broken |
| Patient billing / payments / refunds | ✅ (`patient-bills`, `patient-payments`, `patient-refunds`) | ❌ calls `/patientbilling/*` (non-existent) | ✗ broken |
| IPD | ✅ (`AdmissionController`, `BedController`) | ❌ `/ipd/dashboard` missing; admit/discharge UI absent | ✗ partial |
| Patient portal | ✅ (`PatientPortalController`, `PortalResourceController`) | ❌ all 10 portal pages are placeholders | ✗ broken |
| SaaS billing (operator) | ✅ (`SaasInvoice`/`Coupon`/`Payment`/`Refund`/`Receipt`/`Report`) | ❌ calls `/saasbilling/subscriptions`; no operator console | ✗ broken |

These mirror P0-1/P0-2 in Report 4.

## B.4 Workflow test evidence

Added (untracked, not committed) flow tests:
- `backend/src/test/java/com/hms/flow/FlowJourneyIntegrationTests.java`
- `backend/src/test/java/com/hms/invitation/Flow01Flow02EndToEndIntegrationTests.java`
- `backend/src/test/java/com/hms/invitation/HospitalOwnerInvitationServiceTest.java`
- Root `FLOW-01-02-COMBINED-E2E-VERIFICATION-REPORT.md`

These could not be confirmed as passing in this run — the integration context failed to load
(DB connection exhaustion, `_backend_test.log`). **VERIFY** once the harness is fixed.

---

# PART C — Verification Plan (to close BLOCKED items)

1. Provision an isolated PostgreSQL, run `flywayMigrate` from scratch, then re-run with
   `ddl-auto=validate` → confirm no drift.
2. Run: users.email duplicate insert → expect unique violation (after fix); two org-wide
   subscriptions → expect violation; two live per-branch subscriptions for one branch → expect
   violation (after fix).
3. Fix the test harness pool/context → re-run `mvn test` → expect BUILD SUCCESS (currently 14 errors).
4. Execute FLOW #1 and FLOW #2 against the running stack (owner invite → accept → branch → admin
   invite → accept → staff) and confirm RBAC after the P1-1 permission fix.
