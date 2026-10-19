# Hospital Owner Invitation — Local E2E Final Report

Date: 2026-10-19

## Status: PARTIALLY VERIFIED

The local tenant frontend, Vite proxy, backend health, persisted tenant resolution, route rendering, build, and focused invitation security tests are verified. A fresh resend, email receipt, owner password submission, and first owner login were not performed because they require explicit authorization and secure credentials.

## Port 5173 root cause and repair

- The initial listener was PID `21116`: `node.exe` running `D:\HMS-SaaS\frontend\node_modules\vite\bin\vite.js`.
- It was the verified HMS Vite process, but listened only on IPv6 loopback (`::1:5173`).
- `admin.lvh.me` and `10922.lvh.me` resolve to IPv4 loopback (`127.0.0.1`), so their HTTP requests were refused even while Vite owned the port.
- Only that verified Vite PID was stopped. No unrelated process was terminated and port `5174` was not used.
- `frontend/vite.config.js` now sets `server.host: '127.0.0.1'`.
- The restarted Vite process is PID `10628`, listening at `127.0.0.1:5173`.

## Connectivity and tenant verification

| Check | Result |
| --- | --- |
| `admin.lvh.me` DNS | `127.0.0.1` |
| `10922.lvh.me` DNS | `127.0.0.1` |
| `http://admin.lvh.me:5173/login` | HTTP 200, React shell |
| `http://10922.lvh.me:5173/login` | HTTP 200, React shell |
| `http://10922.lvh.me:5173/accept-invitation` | HTTP 200, React shell |
| Browser render, no-token invitation route | Playwright rendered “Invalid link — This invitation link is missing its token.” |
| Vite host policy | `['admin.lvh.me', '.lvh.me']`; no unrestricted host setting |
| Vite proxy | `/api` targets the configured localhost backend and preserves the tenant host (`changeOrigin: false`) |
| Backend | Java PID `25536`, listening on port 8080; `/actuator/health` reports `UP` |
| PostgreSQL | Confirmed indirectly through live tenant-context response; no direct query, reset, migration, or data mutation was performed |
| `10922` tenant context through Vite proxy | Valid; hospital name is `Aniket Kankal` |
| unknown tenant context through Vite proxy | Tenant host recognised but `valid:false` |

## Invitation URL and security verification

- The persisted routing slug is `10922`; the source builds invitation and login URLs from `Organization.slug`.
- Invitation templates now require both `{slug}` and `__TOKEN__`; a static host override cannot silently create a tenant-mismatched link.
- Tenant-host validation and acceptance reject a token presented from a different or unknown tenant host before invitation details or account creation.
- Raw tokens remain SHA-256 hashed at rest; expiry, row-lock single-use protection, RBAC/branch scoping, FLOW-01/FLOW-02, and subscription controls remain unchanged.
- No raw invitation token, SMTP secret, or password was read, logged, or included in this report.

## Changed files

- `frontend/vite.config.js` — explicit IPv4 loopback binding for `lvh.me` tenant URLs.
- `backend/src/main/java/com/hms/invitation/service/HospitalOwnerInvitationService.java` — mandatory dynamic slug template and tenant-bound validation/acceptance.
- `backend/src/main/java/com/hms/invitation/controller/HospitalOwnerInvitationController.java` — passes request host to invitation service.
- `backend/src/main/resources/application.yml` — dynamic slug default for invitation URLs.
- `backend/src/test/java/com/hms/invitation/HospitalOwnerInvitationServiceTest.java` — persisted-slug and cross-tenant validation/acceptance coverage.
- `backend/LOCAL-GMAIL-SMTP-TESTING.md` — removes obsolete static-host example.

## Automated verification

| Command | Result |
| --- | --- |
| `mvn -q -DskipTests compile` | Passed |
| `mvn -q -Dtest=HospitalOwnerInvitationServiceTest test` | Passed: 11 tests |
| `npm run build` | Passed |
| `npm test -- --run` | Passed: 3 files, 14 tests |
| Headless Playwright tenant-route check | Passed |

## Remaining blockers

1. The previous token is exposed and must not be used.
2. Resend is intentionally not executed: it needs explicit authorization after confirming the pending invitation, intended recipient, SMTP activation, and rate-limit status.
3. Owner password setup and login are intentionally not executed: they need explicit approval immediately before password submission and securely supplied test credentials.
4. The live backend was not restarted, to preserve its existing secure runtime environment. The compiled source and focused tests contain the URL/tenant-bound protection; apply a controlled backend restart before sending the fresh invitation so the running JVM loads this code.

After authorized resend and controlled backend restart, validate that the email URL host is exactly `10922.lvh.me`, then complete the owner password and login checks. Only then can this be marked **FULLY VERIFIED**.
