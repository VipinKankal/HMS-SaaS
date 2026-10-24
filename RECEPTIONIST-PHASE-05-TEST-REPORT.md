# Receptionist Portal Phase 05 — Test Report

| Test | Command / environment | Result |
|---|---|---|
| Frontend build | `npm run build` in `frontend` | PASS; Vite build completed, with large-chunk warning |
| Frontend tests | `npm test -- --run` | PASS in prior recorded run: 5 files, 41 tests |
| Focused changed-file lint | ESLint on changed receptionist files | PASS in prior recorded run |
| Patient registration backend tests | `Test-Postgres.ps1` with matching Java runtime | PASS in prior recorded run: 10 tests |
| Route/security smoke | Playwright anonymous/wrong-role smoke | PASS: 9 checks |
| Authenticated receptionist E2E | Browser with real receptionist fixture | NOT RUN; credentials/live backend unavailable |
| Full PostgreSQL regression | Isolated PostgreSQL runner | BLOCKED in prior run by Java class-file/runtime mismatch |
| SMTP/payment/receipt E2E | External SMTP/payment environment | NOT RUN |

No skipped or unavailable test is represented as a pass. Remaining blockers are environment and missing verified contracts, not hidden test failures.
