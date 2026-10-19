# Hospital Owner Invitation Validation Fix Report

Date: 2026-10-19

## Status: PARTIALLY VERIFIED

## Confirmed root cause

The affected hostname, `ererrrr.lvh.me`, belongs to a separate active organization (`ererrrr`), not to the existing `10922` / Aniket Kankal organization.

Its initial hospital-owner invitation was issued at 10:58 and its email was accepted by SMTP. At 11:03, authorized resend revoked that original invitation and issued a replacement. The replacement is the only `PENDING` invitation and is unexpired; SMTP also accepted its email. An older delivered email therefore contains a revoked token and must fail validation. This is the intended one-time token rotation behavior, not a slug, Host-forwarding, or database lookup defect.

## Persisted evidence (sanitized)

| Item | Result |
| --- | --- |
| `10922` organization | Active; name `Aniket Kankal`; persisted slug `10922` |
| `ererrrr` organization | Active; persisted slug `ererrrr` |
| Original `ererrrr` owner invitation | `REVOKED` at resend time; SHA-256 hash length 64; token not displayed |
| Replacement `ererrrr` owner invitation | `PENDING`, unexpired until 2026-10-22; SHA-256 hash length 64; token not displayed |
| SMTP delivery records | Both invitation notifications are `SENT`; SMTP attempt 1 succeeded for each |
| Tenant resolution | `ererrrr.lvh.me` resolves to valid `ererrrr`; `10922.lvh.me` resolves to valid Aniket Kankal; unknown host is invalid |

## Request and code trace

- React calls `GET /api/v1/invitations/validate?token=...` through `frontend/src/services/invitation.js`.
- Vite forwards `/api` to the backend with `changeOrigin: false`; direct backend tenant-context calls confirm the inbound tenant Host is preserved.
- `HospitalOwnerInvitationController.validate` supplies `HttpServletRequest.getServerName()` to `HospitalOwnerInvitationService.validate`.
- The service SHA-256 hashes the presented token, looks it up through `HospitalOwnerInvitationRepository.findByTokenHash`, verifies the tenant host, then returns validity based on `PENDING` status and expiry.
- Resend intentionally revokes the prior row, retains its audit history, and creates one fresh pending row. It does not update the prior token.

## Security behavior retained

- Invitation URL construction uses persisted `Organization.slug` and requires `{slug}` plus `__TOKEN__` in its configured template.
- Cross-tenant token use is rejected before invitation details or account creation.
- Unknown tenant hosts are rejected.
- Token hash storage, expiry, row-lock single-use acceptance, rate limiting, RBAC, FLOW-01/FLOW-02, and subscription restrictions are unchanged.
- No raw token, full token hash, password, or SMTP secret was printed or stored in this report.

## Runtime state

- PostgreSQL is listening locally and was queried read-only.
- The backend is a current Java process on port 8080, started after the compiled invitation changes.
- Vite is bound to `127.0.0.1:5173`; tenant routes and proxy-host resolution work.

## Changed files

No additional application code change was necessary for this incident: the current persistence and resend implementation correctly protects against reuse of the older token. Earlier tenant URL and host-binding fixes remain in place. This report was added as the investigation artifact.

## Tests and checks

- Previous focused invitation service suite: passed (11 tests), including persisted-slug URL construction and wrong-tenant validation/acceptance rejection.
- Previous frontend suite: passed (14 tests).
- Vite tenant route browser check: passed for direct invitation route rendering without a token.
- Live database inspection: passed, read-only and sanitized.

## Required manual E2E step

Use the newest Gmail message issued immediately after the resend at 11:03, not the earlier message. Its host should be `ererrrr.lvh.me:5173`. Do not resend again without explicit authorization.

Fresh-link validation, password submission, acceptance, token-reuse check, and owner login remain unverified because the raw token was intentionally not displayed or copied and no real password submission was authorized. Do not mark this **FULLY VERIFIED** until the latest authorized invitation is accepted and the intended owner logs in successfully.
