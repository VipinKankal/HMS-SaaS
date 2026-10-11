# HMS SaaS — Pending Tasks (Prioritised Checklist)

- **Audit date:** 2026-10-11
- **Reviewed evidence:** `docs/Project-Remaining-Work-Audit.md`, `docs/P0-Owner-Approval-Packet.md`, `docs/Database-Design-Decision-Register.md`, `docs/Master-Reference-Masters-Slice-Worklog.md`, `docs/Database-V8-Deployment-Preflight.md`, code/test/build state.
- **Priority scale:** P0 = production-blocking, P1 = soon, P2 = when needed.

> Legend: [Decision] = owner decision required; [Code] = implementation; [Docs] = documentation; [Test] = evidence.

---

## Summary

| Priority | Item | Category | Blocked by |
| --- | --- | --- | --- |
| P0 | P0-1…P0-6 owner decisions | Decision | Owner |
| P0 | Master write authorization | Decision+Code | P0-4 |
| P0 | Tenant isolation plan | Decision+Code | P0-1, D-02/D-03/D-04/D-10 |
| P0 | Baseline Git commit | Process | — |
| P0 | Test strategy for DB-less contexts | Test | — |
| P1 | Docker/Testcontainers integration run | Test | Docker env |
| P1 | Doc 04 master endpoint contract + next slice | Docs+Code | — |
| P1 | Database decisions D-02…D-11 | Decision | Owner |
| P1 | Auth endpoints | Code | P0-2, P0-3 |
| P2 | RBAC enforcement | Code | P0-4, P0-5, P0-6 |
| P2 | Frontend phase-1 | Code | Backend APIs, Node env |

---

## P0 — Production-blocking

### 1. Owner decisions P0-1…P0-6 (source: `docs/P0-Owner-Approval-Packet.md`, sab "Pending owner response")
- [Decision] **P0-1** Tenant/branch data scope + enforcement mechanism (har record company/org/branch classified karo).
- [Decision] **P0-2** Uniform identity lookup + email normalization rule (org-scoped login identity?).
- [Decision] **P0-3** Auth + refresh-token lifecycle: access/refresh lifetimes, rotation, lockout, rate limits, sessions.
- [Decision] **P0-4** RBAC + protected-operation evaluation model.
- [Decision] **P0-5** Permission freshness + revocation window (`tokenVersion` semantics).
- [Decision] **P0-6** Branch membership + selection + access rule.

**Why:** Inke bina auth, org/branch, subscription, user ke slices production-implement nahi ho sakte.

### 2. Master write authorization (source: Master worklog OPEN DECISION #5)
- [Decision] Approved master **permission + role ceiling** define karo.
- [Code] Controller/service par authorization enforce karo.
- [Docs] Doc 04 mein define karo.

**Why:** Abhi koi bhi authenticated user (kisi bhi role se) gender/blood masters create/update kar sakta hai.

### 3. Tenant isolation plan (source: P0-1, D-10)
- [Decision] Table/column inventory: har record ka tenant scope + branch-optionality.
- [Code] Server-derived tenant context; client-supplied tenant ID kabhi authority na maano.
- [Docs] Enforced pairs documentation.

### 4. Baseline Git commit
- [Process] `.gitignore` already set; `git add` + ek (ya categorized) baseline commit banao.
- [Process] Future changes `git diff` ke through track honge. **Un-tracked repo = koi review trail nahi.**

### 5. Test strategy redesign (source: Master worklog §"Definition of Done", `HmsSaasApplicationTests`)
- [Test] DB-less context har naye JPA repository ko `@MockitoBean` kar raha hai — **unsustainable**.
- Plan: service-logic tests DB-less (unit), integration tests Testcontainers-pararch, context sweeps modular.

---

## P1 — Soon

### 6. Docker/Testcontainers integration run
- [Test] `DatabaseFoundationIntegrationTests` + masters persistence run Docker available machine par.
- Docker nahi → Testcontainers skip; **skipped ≠ evidence**.

### 7. Master endpoint contract + next slice
- [Docs] Doc 04 mein `gender-masters`/`blood-group-masters` contract add karo.
- [Code] `GET /api/v1/diagnosis-masters` (next unblocked "Pending implementation" area).
- Note: Diagnosis master **tenant-scoped** hoga (organization_id/branch_id) — pehle P0-1 ki scope rule chahiye.

### 8. Database decisions (source: `docs/Database-Design-Decision-Register.md`)
- [Decision] **D-02** unmarked column nullability (Tables 19–21, 23–103 remaining).
- [Decision] **D-03/D-04** full FK inventory + delete/update actions.
- [Decision] **D-05** uniqueness scopes: `gender_masters.code`, `doctor_profiles.user_id` (already dropped), `users.email`.
- [Decision] **D-06** status vocabularies + lifecycle transitions (org/branch/subscription/user…).
- [Decision] **D-07** operational/business indexes + defaults.
- [Decision] **D-10** tenant-scope enforcement (see P0-3).
- [Decision] **D-11** audit/retention/redaction; masters writes ko audit trail.
- [Decision] **D-12/D-13** (register entries).
- [Docs] Approvals ko register mein recorded karo (authoritative process).

### 9. Auth endpoints (source: P0-3, Backend Spec §§10–12)
- [Code] `POST /api/v1/auth/login`, `/refresh`, `/logout`, `/change-password`.
- [Code] Refresh-token hash/rotation/revocation, lockout/rate limits per approved policy.

---

## P2 — When required

### 10. RBAC enforcement
- [Code] Permission evaluation, role-status/scope checks, resource ownership predicates.
- [Code] Branch membership checks (P0-6) + feature entitlement (subscription) checks.

### 11. Frontend phase-1
- [Task] Framework/layout toolchain select (Doc 05 basis).
- [Code] Auth + organization/branch CRUD screens, master screens.
- Depends: backend APIs stable + Node/npm environment.

### 12. Microservice-extraction readiness
- [Code] Billing (patient) vs SaaS billing partition — keep separate; no tax workflow merger.

---

## Along-the-way (low effort, high hygiene)

- [Code] `com.hms.auth` package empty hai — auth slice shuru karte hi populate karo.
- [Docs] `backend/README.md` same-up-to-date rakho (already current).
- [Process] Lint/configuration: checkstyle/spotless optional; `mvn` build is the gate.
- [Test] OpenAPI sanity test (springdoc) optional polish; annotations on master endpoints abhi nahi hain.

---

## Blockers summary

1. **Owner decisions** (P0-1…P0-6, D-02…D-13, master permissions) — biggest blocker.
2. **Docker environment** — integration-test evidence.
3. **Frontend toolchain** — Node/npm not established.
4. **No Git baseline** — history/review processes.

---

*Is list mein koi destructive action recommend nahi hai. Sab "pending" = specified/blocked, verified via docs; koi speculative change counted nahi.*