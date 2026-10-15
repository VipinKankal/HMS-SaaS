# Phase 02 — Backend Dependencies & Live Verification

**Frontend:** `D:\HMS-SaaS\frontend`
**Backend:** `D:\HMS-SaaS\backend` (not modified)
**Contract register:** `docs/PHASE_02_BACKEND_CONTRACT_REGISTER.md` (verified from source)

This document lists exactly what the Phase 02 frontend core depends on from the backend, what has
been verified statically, and what still requires a **running** backend. Nothing here invents a
contract; every item maps to the verified register.

Status labels: **VERIFIED (source)** · **IMPLEMENTED / UNVERIFIED** (frontend code exists, live check
pending) · **BLOCKED** · **NOT STARTED**.

---

## 1. Endpoints the frontend core calls

| # | Method & path | Purpose | Frontend consumer | Live status |
| --- | --- | --- | --- | --- |
| E1 | `POST /api/v1/auth/login` | Sign in (optional `organizationId`, `mfaCode`) | `@hms/api` `authService.login` → `AuthProvider.login` | IMPLEMENTED / UNVERIFIED |
| E2 | `POST /api/v1/auth/refresh` | Rotate refresh + access token | client single-flight refresh + session restore | IMPLEMENTED / UNVERIFIED |
| E3 | `POST /api/v1/auth/logout` | Revoke refresh tokens | `AuthProvider.logout` | IMPLEMENTED / UNVERIFIED |
| E4 | `POST /api/v1/auth/change-password` | Change password (revokes refresh tokens) | `AuthProvider.changePassword` | IMPLEMENTED / UNVERIFIED |
| E5 | `GET /api/v1/me` | Identity + roles/permissions/features | `AuthProvider.refreshIdentity` | IMPLEMENTED / UNVERIFIED |
| E6 | `GET /api/v1/me/permissions` | Permission identifiers | `AuthProvider.refreshIdentity`, `switchBranch` | IMPLEMENTED / UNVERIFIED |
| E7 | `GET /api/v1/me/features` | Feature entitlements | `AuthProvider.refreshIdentity`, `switchBranch` | IMPLEMENTED / UNVERIFIED |
| E8 | `POST /api/v1/me/branches/{branchId}/select` | Branch-scoped access token | `tenantService.selectBranch` → `AuthProvider.switchBranch` | IMPLEMENTED / UNVERIFIED |

Additional verified endpoints are wrapped in `authService` for later phases but are not exercised by
the Phase 02 UI (sessions list/revoke, logout-all, MFA setup/enable/disable/recovery, forgot/reset).

---

## 2. Contract assumptions asserted by automated tests

These are covered without a live backend (deterministic mock adapter). See
`packages/api/src/**/*.test.js`, `packages/auth/src/**/*.test.js`,
`packages/app/src/router/router.test.jsx`.

| # | Assumption | Verified by |
| --- | --- | --- |
| A1 | Success envelope `{success:true,data,message,timestamp,requestId}` unwraps to `data` | `contracts/envelopes.test.js` |
| A2 | Error envelope `{success:false,error:{code,message,details:string[]},requestId}` preserves `code`/`requestId` | `errors/normalizeApiError.test.js` |
| A3 | `X-Request-Id` is a lowercase canonical UUID; response echoes it | `client/requestId.test.js`, `client/client.test.js` |
| A4 | `401` triggers exactly one single-flight refresh; rotated tokens stored; retried once | `client/client.test.js` |
| A5 | Refresh failure clears tokens, fires session-expiry, resets cache | `client/client.test.js`, `AuthProvider.test.jsx` |
| A6 | `429 RATE_LIMIT_EXCEEDED` is not retried | `client/client.test.js` |
| A7 | Non-idempotent mutations are never auto-retried; only idempotent GET transport errors are | `client/client.test.js` |
| A8 | `AuthResponse`/`MeResponse`/`BranchSelectionResponse` shapes are enforced at the boundary | `services/services.test.js`, `contracts/envelopes.test.js` |
| A9 | Login prunes `undefined` fields; branch id is path-encoded | `services/services.test.js` |
| A10 | Branch selection mints a new **access** token and preserves the refresh token | `services/services.test.js`, `AuthProvider.test.jsx` |
| A11 | Tenant scope isolates query keys; scope change clears scoped cache | `query/queryKeys.test.js`, `AuthProvider.test.jsx` |

---

## 3. Live verification checklist (requires a running backend)

The backend was **not** started in this phase (it requires Java/Maven/PostgreSQL). To promote the
IMPLEMENTED / UNVERIFIED items above, run the backend and execute:

- [ ] `POST /api/v1/auth/login` returns `AuthResponse` with `tokenType:"Bearer"` and `expiresIn` in
      **seconds**; invalid password returns `401 AUTH_INVALID_CREDENTIALS`.
- [ ] MFA-enabled privileged role without `mfaCode` returns `401 AUTH_MFA_REQUIRED`; supplying
      `mfaCode` succeeds.
- [ ] Every request without a valid `X-Request-Id` is accepted (server generates one) and responses
      echo a lowercase UUID; a non-UUID gives `400 INVALID_REQUEST_ID`.
- [ ] `GET /api/v1/me` returns `id/organizationId/branchId/roles/permissions/features`.
- [ ] `POST /api/v1/auth/refresh` with a valid refresh token rotates it; reusing the old refresh
      token fails.
- [ ] `POST /api/v1/me/branches/{id}/select` returns a new `accessToken` and **no** `refreshToken`.
- [ ] `POST /api/v1/auth/logout` invalidates refresh tokens; a subsequent refresh returns 401.
- [ ] CORS preflight from the configured web origin allows only
      `Authorization, Content-Type, X-Request-Id, Idempotency-Key` and exposes `X-Request-Id, Retry-After`.
- [ ] Confirm whether envelope `timestamp` serializes as an epoch **number** or ISO string on this
      build (both are accepted by the frontend schemas — register discrepancy D8).
- [ ] Rate limiting returns `429 RATE_LIMIT_EXCEEDED` with `Retry-After` (not auto-retried).

---

## 4. How to point the frontend at the backend

1. Copy `.env.example` to `.env.local`.
2. Set `VITE_API_BASE_URL` to the backend origin + version path, e.g. `https://localhost:8443/api/v1`.
3. Set `VITE_APP_ENV` (`development`/`test`/`staging`/`production`). Staging/production require HTTPS
   (enforced at client construction).
4. Optionally set `VITE_SESSION_STORAGE=session` to persist the refresh token for the tab (ADR 0006).

No backend secrets are read or stored by the frontend; only `VITE_`-prefixed public values are used.

---

## 5. Blockers and notes

| Item | Status | Detail |
| --- | --- | --- |
| Live endpoint verification (E1–E8) | BLOCKED | Backend not running; requires Java/Maven/PostgreSQL. Static contract verified from source. |
| Envelope `timestamp` runtime type | UNVERIFIED | Accepted as string **or** number per discrepancy D8. |
| Desktop packaging (`build:desktop`) | ENV BLOCKER | Electron Forge's system check cannot read the npm version under the host's Node 26; use the approved Node 22 toolchain. Source bundles compile (see Phase 02 status). |
| Idempotency-Key | NOT STARTED (by design) | No verified per-endpoint opt-in list; pass-through only, not auto-added. |
| Company switching | N/A | No company-switch endpoint exists; only branch selection. |
