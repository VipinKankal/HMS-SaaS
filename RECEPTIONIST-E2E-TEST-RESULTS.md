# Receptionist test results

Executed 2026-10-21.

| Check | Result | Evidence |
|---|---|---|
| Frontend production build | PASS | `npm run build`; Vite completed successfully. Existing chunk-size warning: 736.49 kB JS. |
| Existing frontend unit tests | PASS | `npm test -- --run`: 3 files, 30 tests passed. |
| Receptionist browser E2E | NOT RUN | No authenticated receptionist fixture/browser test was present; no fake backend session was introduced. |
| PostgreSQL workflow/concurrency regression | NOT RUN | Not run in this change; no database mutation or Flyway repair/clean was performed. |
| Admission/discharge/payment E2E | PARTIAL | UI uses verified canonical endpoints and hides privileged actions; full live-service journeys require PostgreSQL fixture execution. |

Initial test execution inside the sandbox could not spawn esbuild (`EPERM`); the same commands completed successfully with approved process execution.
