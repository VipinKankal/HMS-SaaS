# Hospital Owner Gmail Invitation Fix Report

Date: 2026-10-18

## Root cause

The live development process cannot send invitation email: its effective runtime does not have `HMS_MAIL_PASSWORD`, and the captured Spring condition report shows `hms.mail.enabled` was not `true`. Consequently `SmtpNotificationProvider` was not instantiated. The notification worker was instantiated and polling the durable queue, but there was no SMTP provider available to dispatch EMAIL notifications.

This is a runtime-secret/configuration issue, not an invitation-token or tenant-link issue. No SMTP attempt was made with missing credentials and no fake success was recorded.

## Existing hospital inspection

Hospital in scope: `683146b9-53cc-4bd6-9e11-711626c05019` (`10922`).

- The live tenant context endpoint resolved slug `10922` from PostgreSQL as an active hospital, confirming the organization is present.
- Notification worker condition matched and the worker log showed periodic durable-queue polling.
- The active process environment exposed no database credentials to this shell, and `psql` is unavailable. To avoid using or printing credentials, owner email, invitation row/token status, and notification delivery rows were not queried directly.
- Existing logs did not contain a sanitized delivery attempt for this specific hospital. They did show the disabled SMTP-provider condition above.

## Changes

- `backend/src/main/java/com/hms/invitation/service/HospitalOwnerInvitationService.java`
  - Added authorized resend with five-minute rate limiting.
  - Revokes the existing pending invitation, rotates to a fresh token, retains the audit trail, rejects an existing owner account, and queues through the existing after-commit outbox path.
- `backend/src/main/java/com/hms/invitation/controller/HospitalOwnerInvitationController.java`
  - Added `POST /api/v1/invitations/{id}/resend`.
- `frontend/src/services/invitation.js`
  - Added authenticated resend API client method.
- `frontend/.super-admin-source/frontend/src/pages/super-admin/HospitalDetails.jsx`
  - Added a Resend Invitation action for pending invitations and refreshes their state after queueing.

## Delivery guarantees retained

- Provisioning creates the owner invitation in the same business transaction.
- Notification event handling persists a durable notification before commit and schedules dispatch after commit.
- SMTP is called outside the provisioning transaction; transient SMTP failure cannot roll back a hospital.
- Notification claims are atomic; attempt counts, sanitized failures, and bounded retry backoff are persisted. Existing maximum attempts remain three.
- Invitation tokens are SHA-256 hashed at rest, expire, and are single-use. No token or SMTP secret was printed or logged.
- Local invitation URL uses the persisted tenant slug and existing `/accept-invitation?token=…` route. Acceptance redirects to the tenant login URL; subscription payment state is unchanged.

## SMTP validation

Expected runtime variables are `HMS_MAIL_ENABLED=true`, Gmail host/port/STARTTLS, username/from address, and non-empty `HMS_MAIL_PASSWORD`.

Observed safely: `HMS_MAIL_PASSWORD` is absent from the current process environment; no mail-enabled override is present. The runtime logs confirm SMTP provider creation was skipped. Live Gmail SMTP submission and inbox receipt are therefore **unverified**.

## Tests run

| Command | Result |
| --- | --- |
| `mvn -q -DskipTests compile` | Passed |
| `mvn -q -Dtest='*Invitation*Test,*Notification*Test' test` | Passed |
| `npm run build` | Passed |
| `npm test -- --run` | Passed: 3 files, 14 tests |

## Remaining blocker and required next step

Restart the backend with `HMS_MAIL_ENABLED=true` and an existing secure `HMS_MAIL_PASSWORD` supplied to that backend process. Then authorize one disposable recipient and use the pending-invitation Resend action once. Verify notification status/log shows SMTP acceptance; independently check the recipient inbox before calling delivery received. The issue is not marked fully fixed until that controlled real delivery is verified.

## 2026-10-19 tenant-link correction addendum

### Root cause

The affected hospital's persisted slug is `10922`, but the email contained the unrelated static host `aniket-kankal`. The invitation service replaced `{slug}` when it appeared in the configured template, but it allowed a configured static hostname. That made a stale `HMS_INVITATION_ACCEPT_URL_TEMPLATE` capable of producing a link unrelated to the persisted organization routing identity. Public invitation validation and acceptance also did not previously verify that a token was being used from its owning tenant hostname.

### Changed files

- `backend/src/main/java/com/hms/invitation/service/HospitalOwnerInvitationService.java`
  - Requires both `{slug}` and the token placeholder in invitation URL templates.
  - Builds the tenant host exclusively from `Organization.slug`.
  - Binds validation and acceptance to the invitation organization whenever the request originates on a tenant hostname; a different or unknown tenant hostname is rejected without revealing the token.
- `backend/src/main/java/com/hms/invitation/controller/HospitalOwnerInvitationController.java`
  - Supplies the request hostname to invitation validation and acceptance.
- `backend/src/main/resources/application.yml`
  - Uses a dynamic `{slug}` production default.
- `backend/src/test/java/com/hms/invitation/HospitalOwnerInvitationServiceTest.java`
  - Covers slug substitution (`10922`) and cross-tenant token rejection.
- `backend/LOCAL-GMAIL-SMTP-TESTING.md`
  - Removes the obsolete static-host template example.

### Verified results

| Check | Result |
| --- | --- |
| `10922.lvh.me` DNS | Resolves to `127.0.0.1` |
| erroneous `aniket-kankal.lvh.me` DNS | Resolves to `127.0.0.1`; therefore the failure was a missing local Vite listener, not DNS |
| Vite tenant allow-list | `.lvh.me` permits valid dynamic tenant subdomains |
| React route | `/accept-invitation` is registered |
| URL generation unit test | Passes and produces the persisted-slug host |
| wrong tenant token unit tests | Passes for both validation and acceptance; rejected before invitation details or account creation |
| frontend tests | 14 tests passed |

### Constraints and required action

No database was reset and no hospital, owner, invitation, or token record was created or duplicated. PostgreSQL (`localhost:5432`) was not listening during this correction, so a fresh live acceptance/login flow could not be completed from this session. Vite was also not persistently available after the automated process session, so browser navigation could not be completed here. The prior token must be treated as exposed: once the backend and database are running, use the existing **Resend Invitation** action to revoke/rotate it and send a fresh link. Do not paste the resulting raw token into logs, tickets, or this report.

Focused backend verification passed: `mvn -q -Dtest=HospitalOwnerInvitationServiceTest test` (11 tests). `npm test` passed (14 tests). The full `mvn -q test` run was attempted; Docker/Testcontainers was unavailable, causing database-backed integration suites to be skipped or fail setup. The focused unit suite and all non-container frontend tests remain green.

## 2026-10-19 `sveea` invitation validation verification

### Result

No new invitation-code defect was found in the active `sveea` flow. The persisted hospital is active with code `10010` and slug `sveea`; code and slug are distinct. The invitation hostname is correctly derived from the persisted slug:

`http://sveea.lvh.me:5173/accept-invitation?token=…`

The latest invitation is `PENDING`, unexpired, and has a SHA-256 token digest of the expected length. The Gmail outbox link token was compared to that digest entirely in process memory; only the boolean result was returned and it matched. No raw token, token hash, recipient, or email body was exposed.

### Live routing and API checks

| Check | Result |
| --- | --- |
| `sveea.lvh.me` through Vite `/api/v1/auth/tenant-context` | HTTP 200; tenant host valid and slug `sveea` |
| Direct backend request with `Host: sveea.lvh.me` | HTTP 200; same valid tenant context |
| Latest Gmail link token through Vite `/api/v1/invitations/validate` | HTTP 200 |
| Invitation state change during verification | None; validation does not accept, revoke, or resend |

Vite uses same-origin `/api/v1` and preserves the Host header (`changeOrigin: false`). The public React route is registered at `/accept-invitation`; it invokes `GET /api/v1/invitations/validate?token=…`, does not require login, and posts acceptance only after password entry. Backend validation and acceptance bind a token to the owning tenant hostname, reject unknown/wrong tenant hosts, and retain hashing, expiry, single-use locking, and resend rate limiting.

### Root cause assessment and next step

Because the exact current email token validates as HTTP 200 on its owning hostname, the previously displayed unavailable page was not produced by the latest active `sveea` invitation. It is consistent with an older/revoked link or browser state. Use only the newest Gmail message, copy the complete link without modification, and open it on this same computer at `sveea.lvh.me:5173`. Do not resend while this pending invitation is valid. If a new invitation is later authorized, resend exactly once; it will revoke the old token.

No real invitation was resent, accepted, or used for password setup during this verification. Owner password setup/login therefore remain manual E2E steps and are not marked verified. No source file changed for this investigation; the existing implementation and running route were verified.

## 2026-10-19 `INVALID_REQUEST_ID` frontend correction

### Root cause

The root frontend Axios client and the active Super Admin Axios client generated request IDs with `crypto.randomUUID()` but fell back to a non-UUID `hms-…` value. On local HTTP tenant hosts, `randomUUID()` may be unavailable. The backend correctly rejected that fallback with HTTP 400 `INVALID_REQUEST_ID`.

### Changed files

- `frontend/src/lib/axios.js`
- `frontend/.super-admin-source/frontend/src/lib/axios.js`
- `frontend/src/__tests__/auth.test.js`

Both Axios interceptors now generate RFC 4122 canonical UUID v4 values using `crypto.randomUUID()` when available, otherwise cryptographically secure `crypto.getRandomValues()`. They fail closed if Web Crypto is unavailable; insecure `Math.random()` is not used. The backend request-ID validation was not altered.

### Verification

| Check | Result |
| --- | --- |
| Root frontend test suite | Passed: 3 files, 15 tests |
| Root frontend production build | Passed |
| Vite restart | Verified HMS Vite process restarted on `127.0.0.1:5173` |
| Live proxy validation request, canonical UUID header, disposable invalid token | HTTP 404 `INVITATION_NOT_FOUND`; not HTTP 400 `INVALID_REQUEST_ID` |

No real invitation was resent, accepted, or used. The valid `sveea` token remained untouched. A fully successful disposable invitation page validation requires a disposable provisioned invitation fixture; no real email or owner account was created for this request.
