# Appointment Management V1.1 — Test Results

| Command | Result |
|---|---|
| `mvn -B -Dmaven.repo.local=D:\HMS-SaaS-review-m2 -Dtest=AppointmentSecurityTest,AppointmentAvailabilityTest,OpdVisitServiceTest test` | Passed: 14 tests, 0 failures/errors/skips |
| `npm run test -- --run src/__tests__/appointment-fees.test.jsx` | Passed: 3 tests, 0 failures |

The initial Maven attempt using the shared user cache could not acquire an active dependency lock; the isolated existing Maven cache resolved that environment conflict. Vitest required permission to launch Vite/esbuild outside the sandbox and then passed. React Router future-flag warnings were emitted; they are not test failures.

No full suite, authenticated browser flow, printer hardware, or migration run was performed for this focused integration.
