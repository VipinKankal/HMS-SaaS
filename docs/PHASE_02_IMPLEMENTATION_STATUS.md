# Phase 02 — Implementation Status

**Document:** DOCUMENT #3 — Phase 02: Frontend Core & Existing Backend API Integration
**Frontend root:** `D:\HMS-SaaS\frontend`  ·  **Backend:** `D:\HMS-SaaS\backend` (not modified)
**Contract register:** `docs/PHASE_02_BACKEND_CONTRACT_REGISTER.md`
**Backend dependencies:** `docs/PHASE_02_BACKEND_DEPENDENCIES.md`
**Decisions:** `frontend/docs/architecture-decisions/0006-credential-persistence-strategy.md`

Status labels: **COMPLETED** (implemented + verified) · **IMPLEMENTED / UNVERIFIED** (code exists,
live/runtime verification unavailable) · **BLOCKED** · **NOT STARTED**.

---

## Environment

| Item | Value |
| --- | --- |
| Node.js (installed) | v26.11.1 |
| npm (installed) | 11.20.0 |
| Node.js (approved, `.nvmrc`) | 22 LTS |
| Toolchain caveat | Node 26 breaks `extract-zip@2` (Electron) and Electron Forge's npm-version check — use Node 22 |

---

## Step status (DOCUMENT #3 sections)

| § | Area | Status | Evidence |
| --- | --- | --- | --- |
| 01 | Phase objective | COMPLETED | Core scaffolded: client, session, RBAC, tenancy, query, router, validation, errors, observability |
| 02 | Backend contract discovery | COMPLETED (source) / live UNVERIFIED | `docs/PHASE_02_BACKEND_CONTRACT_REGISTER.md` — verified from Spring source + `api-inventory.json`; live `/v3/api-docs` not fetched (backend not running) |
| 03 | API client structure | COMPLETED | `packages/api/src/client/createClient.js` + interceptors; centralized Axios; `createApi` factory |
| 04 | Envelope handling | COMPLETED | `packages/api/src/contracts/envelopes.js` (`unwrapEnvelope`, `parseContract`); tests |
| 05 | Request policy | COMPLETED | `X-Request-Id` (canonical UUID), Bearer, skipAuth, bounded GET retry, 429 no-retry (`client.test.js`) |
| 06 | Authentication integration | COMPLETED | `@hms/auth` `AuthProvider`, `authService`, `hooks.js`; tested via mock adapter |
| 07 | Token/cookie storage decision | COMPLETED | ADR 0006 (bearer, memory/session/secure); `@hms/config` `sessionPersistence`; no cookies |
| 08 | Refresh concurrency & logout | COMPLETED | Single-flight refresh + rotation, expiry clearing, logout/change-password (`client.test.js`, `AuthProvider.test.jsx`) |
| 09 | Permissions & feature entitlements | COMPLETED | `packages/auth/src/permissions.js` + `usePermissions`/`useFeatures`; `permissions.test.js` |
| 10 | Tenant & branch context | COMPLETED | `tenantService.selectBranch`; `switchBranch` preserves refresh token; scoped cache isolation (`AuthProvider.test.jsx`, `queryKeys.test.js`) |
| 11 | TanStack Query design | COMPLETED | `packages/api/src/query/queryClient.js` + `queryKeys.js`; retry policy, sensitive options, scope reset/invalidate |
| 12 | React Router & guards | COMPLETED | `packages/app/src/router/{index,guards,routes}.jsx`; `router.test.jsx` (6 scenarios) |
| 13 | State boundaries | COMPLETED | Server state in TanStack Query; session in React context; no cross-store leakage |
| 14 | Zod boundary validation | COMPLETED | `packages/validation` reconciled to verified contract (0-based paging, `details:string[]`, `AuthResponse`, `MeResponse`, branch selection) — 14 tests |
| 15 | Error taxonomy | COMPLETED | `packages/api/src/errors/{ApiError,normalizeApiError}.js`; 15 tests |
| 16 | Observability & privacy | COMPLETED | `packages/api/src/observability/errorReporter.js` — sanitized category/code/status/requestId/operation/release/env; omits message + payloads; 6 tests |
| 17 | Integration test matrix | COMPLETED (deterministic) / live UNVERIFIED | All matrix rows covered by mock-adapter tests; live run pending (`PHASE_02_BACKEND_DEPENDENCIES.md §3`) |
| 18 | Backend dependency register | COMPLETED | `docs/PHASE_02_BACKEND_DEPENDENCIES.md` |
| 19 | Definition of Done | COMPLETED except live session check + desktop packaging | See checklist below |

---

## Commands executed and results

| Command | Result |
| --- | --- |
| `npm test` | **PASS** — 20 files, **137 tests** (baseline Phase 01 = 37) |
| `npm run lint` | **PASS** — 0 errors, 0 warnings |
| `npm run format:check` | **PASS** — all files Prettier-clean |
| `npm run build:web` | **PASS** — 173 modules; `dist/assets/index-B-CjgBKW.js` 370.65 kB (116.10 kB gzip) |
| `npm run test:e2e` | **PASS** — 1 passed (Playwright, chromium `web-shell.spec.js`) |
| `npm run build:desktop` | **BLOCKED (environment)** — Electron Forge system check: `Checking package manager version [FAILED: Could not check npm version "undefined", assuming incompatible]` under Node 26 |
| Desktop source bundles | **PASS** — `npx vite build --config vite.main.config.mjs` / `vite.preload.config.mjs` compile |

### Test breakdown (137)

| Suite | Tests |
| --- | --- |
| `packages/api` — client | 15 |
| `packages/api` — normalizeApiError | 15 |
| `packages/api` — services | 11 |
| `packages/api` — envelopes | 6 |
| `packages/api` — observability | 6 |
| `packages/api` — queryKeys | 4 |
| `packages/api` — requestId | 2 |
| `packages/auth` — sessionMachine | 7 |
| `packages/auth` — AuthProvider | 7 |
| `packages/auth` — createTokenStore | 6 |
| `packages/auth` — permissions | 5 |
| `packages/app` — router guards | 6 |
| `packages/app` — App / InitializationGate | 2 |
| `packages/validation` | 14 |
| `packages/config` | 7 |
| `packages/shared` | 5 |
| `packages/desktop-bridge` | 2 |
| `tests/architecture.test.js` | 9 |
| `tests/electron-security.test.js` | 8 |

> React Router v7 future-flag warnings appear in stderr during tests; they are informational and do
> not fail the suite.

---

## Definition of Done (§19)

- [x] OpenAPI contract reviewed — verified from source + inventory; live export deferred (register)
- [x] Axios centralized — single client factory; no direct Axios in app code
- [x] Response/error normalization tested — envelopes + taxonomy suites
- [ ] Session lifecycle verified against **real** backend — IMPLEMENTED / UNVERIFIED (no running backend)
- [x] Browser and desktop credential strategy reviewed — ADR 0006 + security tests
- [x] Permission and feature helpers tested
- [x] Tenant/branch cache isolation tested
- [x] Router guards tested
- [x] Zod schemas reconciled to API
- [x] Sensitive logging redacted — `errorReporter` omits message/payloads/tokens; architecture test forbids Node/Electron imports in packages
- [x] No speculative API usage in production code — only verified endpoints wrapped
- [x] Acceptance evidence recorded — this document + register + dependency register

---

## Unverified / blockers

| Item | Status | Note |
| --- | --- | --- |
| Live endpoint verification (login/refresh/logout/me/branch-select) | BLOCKED | Backend requires Java/Maven/PostgreSQL; contract verified statically. Checklist in `PHASE_02_BACKEND_DEPENDENCIES.md §3` |
| Desktop packaging (`build:desktop`) | ENV BLOCKER | Electron Forge npm-version check fails under Node 26; run with approved Node 22 toolchain |
| Envelope `timestamp` runtime type | UNVERIFIED | Accepted as string or number (discrepancy D8) |
| Idempotency-Key auto-add | NOT STARTED (by design) | No verified per-endpoint opt-in list; pass-through only |
| Packaged GUI launch on Windows | IMPLEMENTED / UNVERIFIED | Packaging + sandboxed renderer previously verified (Phase 01) |

---

## Implementation notes / deviations

1. **jsdom `Request` shim.** React Router's data router constructs `Request` objects; jsdom + Node's
   undici `AbortSignal` globals are incompatible, so `tests/setup.js` installs a minimal guarded
   `Request` shim. Test-only; no effect on production bundles.
2. **Token-store injected, not hard-wired.** `@hms/api` depends only on the token-store contract, so
   shared packages never import Electron/Node (architecture test enforces this).
3. **Observability callback contract.** `errorReporter` receives the normalized error; wrap it with
   `createErrorReporter({ sink })` to obtain the sanitized record (composition tested in
   `client.test.js`).
4. **ADR 0004 superseded.** The deferred cookie/bearer decision is resolved by ADR 0006 (bearer only).

---

## Next step

Phase 02 core is implemented and verified at the unit/integration level; live backend and desktop
packaging remain gated by environment. **Stopping at the Phase 02 gate** — no Phase 03 work started.
Explicit approval is required before beginning Phase 03.
