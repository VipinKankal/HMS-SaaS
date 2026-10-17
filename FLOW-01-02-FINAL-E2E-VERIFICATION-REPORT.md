# FLOW-01 & FLOW-02 final E2E verification report

Verified on 2026-10-17 (Asia/Kolkata). This report records executed evidence only.

## Executive summary

Backend FLOW-01 and FLOW-02 integration coverage is **PASS**: 10 integration tests ran against a fresh, disposable PostgreSQL 18 cluster and completed successfully. The frontend lint, production build, and 12 unit tests are also **PASS**. Browser Playwright E2E remains **BLOCKED** because this environment cannot connect to Docker Desktop's named-pipe API; it was not marked as passed.

The implementation includes a Super Admin-only onboarding wizard, reusable invitation acceptance screen, owner/admin account provisioning, branch-scoped administrator invitations, and database-enforced live-subscription uniqueness.

## Implementation gap matrix

| Flow | Required page | Existing file | Backend API | Status | Action |
|---|---|---|---|---|---|
| FLOW-01 | Hospital onboarding | `frontend/src/modules/HospitalOnboarding.jsx` | organizations, branches, plans, subscriptions, invitations | Working | Reused; restricted to `SUPER_ADMIN` |
| FLOW-01 | Owner invitation acceptance | `frontend/src/modules/auth/AcceptInvitation.jsx` | invitation validate/accept | Working | Reused for owner and administrator |
| FLOW-02 | Branch subscriptions | `frontend/src/modules/HospitalOnboarding.jsx` | subscriptions | Working | Reused; one subscription is created per selected branch |
| FLOW-02 | Owner/admin/staff lifecycle | `frontend/src/modules/UserManagement.jsx` | invitations/users/branches | Working at backend | Browser workflow blocked pending Docker access |

## Frontend routes and API integration

| Frontend page | Method | Backend URL | Authorization | Status |
|---|---:|---|---|---|
| Login | POST | `/api/v1/auth/login` | Public | Integrated |
| Invitation acceptance | GET/POST | `/api/v1/invitations/validate`, `/api/v1/invitations/accept` | Public token validation | Integrated |
| Hospital onboarding | GET/POST | `/api/v1/companies/current`, `/api/v1/plans`, `/api/v1/organizations`, `/api/v1/branches`, `/api/v1/subscriptions`, `/api/v1/invitations` | SUPER_ADMIN (backend authorization remains authoritative) | Integrated |
| Branch/staff management | GET/POST | `/api/v1/branches`, `/api/v1/users`, `/api/v1/invitations` | HOSPITAL_OWNER/HOSPITAL_ADMIN, organization and branch scoped | Backend verified |
| Patient and operations navigation | GET/POST | Existing patient, appointment, OPD, laboratory, radiology and billing endpoints | Permission and branch scoped | Existing routes retained |

The principal frontend routes are `/login`, `/accept-invitation`, `/internal/dashboard`, `/internal/saas/onboarding`, `/internal/users`, `/internal/branches`, `/internal/patients`, and the existing clinical/operations routes. Route guards are present, while backend checks are covered by the integration suite.

## Database, Flyway, subscription, invitation and isolation verification

- A fresh temporary PostgreSQL cluster was created by `backend/scripts/Test-Postgres.ps1` on a separate loopback port. No development or production database was altered.
- Flyway applied the migration chain through the new `V34__organization_subscription_scope_uniqueness.sql`.
- `V33` protects active/trial branch subscriptions; V34 adds the corresponding organization-level partial unique index for `branch_id IS NULL`.
- `SubscriptionService` now gives a deterministic `SUBSCRIPTION_ALREADY_ACTIVE` validation error before attempting a duplicate active/trial subscription.
- The invitation acceptance path provisions roles, permissions, and branch assignments transactionally. A defect that threw after creating a tenant role was corrected.
- Executed backend tests include owner/admin invitation acceptance, one-time/expired/revoked invitation handling, concurrent acceptance, organization isolation, branch isolation, staff role controls, cross-branch rejection, and single/multiple branch subscription rules.

## COMPANY_ADMIN cleanup

The FLOW onboarding frontend now permits only `SUPER_ADMIN`; it no longer treats `COMPANY_ADMIN` as an onboarding authority. Existing legacy backend references and any installed role assignments were deliberately not deleted or reassigned, because deleting or migrating live authorization data requires explicit approval and a data migration plan.

## Files created or modified in this verification

- `frontend/eslint.config.js` — ignores generated Playwright artifacts.
- `frontend/src/modules/HospitalOnboarding.jsx` — onboarding access restricted to `SUPER_ADMIN`.
- `backend/src/main/resources/application.yml` and `application-staging.yml` — repaired malformed YAML and removed COMPANY_ADMIN from default MFA target roles.
- `backend/src/main/java/com/hms/rbac/service/TenantRoleProvisioner.java` — returns a newly saved role after permission linking instead of unconditionally throwing.
- `backend/src/main/java/com/hms/subscription/repository/SubscriptionRepository.java`
- `backend/src/main/java/com/hms/subscription/service/SubscriptionService.java`
- `backend/src/test/java/com/hms/subscription/SubscriptionServiceTest.java`
- `backend/src/main/resources/db/migration/V34__organization_subscription_scope_uniqueness.sql`

## Test evidence

| Check | Result | Evidence |
|---|---|---|
| Backend compile | PASS | `mvn -q -DskipTests compile` |
| Subscription unit test | PASS | clean focused Maven test (9 tests) |
| FLOW backend integrations | PASS | `backend/target/codex-flow01-flow02-final.log`: 10 tests, 0 failures, 0 errors |
| Frontend lint | PASS with 1 warning | `npm run lint`; no errors; Fast Refresh export warning in router |
| Frontend production build | PASS | `npm run build` |
| Frontend unit tests | PASS | `npm test -- --run`: 12 tests, 0 failures |
| Browser Playwright E2E | BLOCKED | Docker Desktop named-pipe access denied; prior report also records a 60s browser timeout before this verification |

## Remaining defects and blockers

1. Browser E2E needs Docker Desktop API access (or an alternative user-authorized disposable PostgreSQL runner) before it can be executed and marked PASS.
2. The generic dashboard remains intentionally sparse; role-specific live-data dashboard completion requires endpoint-by-endpoint UI work beyond the executed backend lifecycle tests. It is not represented as verified.
3. Legacy `COMPANY_ADMIN` backend code and database assignments require a separately approved migration/retirement plan; no existing role assignments were altered.

## Production readiness verdict

**CONDITIONALLY READY — not complete.** Core backend flow and subscription/invitation isolation verification pass, as do frontend build and unit quality gates. Completion requires successful browser E2E execution and the remaining role-specific dashboard/legacy-role retirement work described above.
