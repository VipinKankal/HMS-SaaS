# FLOW-01 / FLOW-02 browser E2E final report

Verified 2026-10-17 (Asia/Kolkata). Results below are evidence-based.

## Summary

Native Windows Playwright support was added without changing the existing Docker runner. The native harness creates a fresh PostgreSQL 18 cluster, runs Flyway, starts Spring Boot, checks `/actuator/health`, starts Vite through the existing Playwright configuration, and cleans the temporary cluster up afterwards.

The initial native run identified and fixed a harness defect: Playwright was launched from `frontend/e2e`, which skipped `playwright.config.js` and left browser pages without a base URL. The corrected run loaded the configuration and executed Chromium. Its four negative browser paths passed. The two positive flow tests are **FAIL**, not PASS: a second overlapping local execution reused the fixed temporary port and terminated the first isolated database while it was in use, producing backend HTTP 500 login failures. No application behavior was treated as verified by that failed run.

## Native setup

- Node: v26.11.1; npm: 11.20.0; Playwright: 1.64.1.
- Native PostgreSQL binaries: `C:/Program Files/PostgreSQL/18/bin`.
- Backend URL when running: `http://127.0.0.1:18080`; health endpoint: `/actuator/health`.
- Frontend URL: `http://localhost:5173` from `playwright.config.js`.
- Isolated database: `hms_e2e` on a temporary, loopback-only cluster.
- Flyway applied migrations V1–V34 in the successful startup trace.

Reproducible clean command (do not run concurrently):

```powershell
cd D:\HMS-SaaS\frontend
.\e2e\run-e2e-native.ps1 -PgPort 55442 -BackendPort 18082
```

## Page / API matrix

| Role | Page | Component | API | Status |
|---|---|---|---|---|
| SUPER_ADMIN | Hospital onboarding | `modules/HospitalOnboarding.jsx` | organizations, branches, plans, subscriptions, invitations | Integrated; positive browser run interrupted |
| HOSPITAL_OWNER | Invitation acceptance and staff/admin management | `modules/auth/AcceptInvitation.jsx`, `modules/UserManagement.jsx` | invitations, users, branches | Integrated; positive browser run interrupted |
| HOSPITAL_ADMIN | Assigned branch staff area | `modules/UserManagement.jsx` | users, branches | Backend verified previously; browser run interrupted |

## Test results

| Test | Command | Result | Evidence |
|---|---|---|---|
| Native config discovery | `run-e2e-native.ps1` (first run) | FAIL then fixed | Initial `page.goto('/login')` invalid URL; runner now launches from frontend root |
| Invitation missing token | corrected native runner | PASS | Playwright output: test 2 |
| Unknown invitation token | corrected native runner | PASS | Playwright output: test 3 |
| Unauthenticated internal route | corrected native runner | PASS | Playwright output from same run |
| Unknown route | corrected native runner | PASS | Playwright output from same run |
| FLOW-01 positive browser onboarding | corrected native runner | FAIL | `frontend/test-results/...flow1.../error-context.md`; backend login returned 500 after test-cluster port collision |
| FLOW-02 positive browser owner/admin path | corrected native runner | FAIL | `frontend/test-results/...flow2-owner.../error-context.md`; same isolated-cluster collision |
| Backend FLOW integration | isolated PostgreSQL suite | PASS | `backend/target/codex-flow01-flow02-final.log`, 10 tests, 0 failures/errors |
| Frontend lint/build/unit tests | npm scripts | PASS | 0 lint errors, production build succeeded, 12 unit tests passed |

## Security and persistence evidence

The previously executed isolated backend suite verifies invitation token lifecycle, concurrent acceptance, organization isolation, branch isolation, branch-pinned administrator assignment, and subscription scope rules. V34 enforces organization-level active/trial subscription uniqueness; V33 enforces branch-level uniqueness. The UI navigation now exposes onboarding only to `SUPER_ADMIN`, removing `COMPANY_ADMIN` from its platform menu role check. Legacy database assignments were not changed.

## Files changed in this browser-verification pass

- `frontend/e2e/run-e2e-native.ps1` — native, disposable PostgreSQL browser test harness.
- `frontend/src/layouts/DashboardLayout.jsx` — removes `COMPANY_ADMIN` from the SaaS navigation role gate.
- This report.

## Remaining issues and verdict

**NOT COMPLETE.** Positive FLOW-01 and FLOW-02 browser tests need one clean, non-overlapping native harness execution. Existing positive test coverage also currently models two branches in FLOW-02, not the required three; add the third-admin scenario before final production approval. No production SMTP delivery was tested; invitations used the application’s isolated test persistence/URL flow only.
