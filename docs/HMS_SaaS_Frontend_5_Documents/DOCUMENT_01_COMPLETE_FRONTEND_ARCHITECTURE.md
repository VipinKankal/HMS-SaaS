# 📘 DOCUMENT #1 — COMPLETE FRONTEND ARCHITECTURE & INFRASTRUCTURE SPECIFICATION

**Project:** HMS SaaS Frontend / Windows Desktop
**Document purpose:** Master frontend-only architecture and delivery contract
**Status:** Proposed engineering specification — implementation not verified
**Backend status:** Existing and complete; integration only
**Scope boundary:** Infrastructure and engineering; UI/UX design deferred

---

## Governing Principles

1. The Java Spring Boot REST backend and PostgreSQL database are **already implemented**; this project plans only frontend and Windows desktop engineering.
2. Existing `/api/v1` OpenAPI contracts, permissions, tenant rules and response schemas are authoritative. Never invent an endpoint or assume an offline-specific API exists.
3. PostgreSQL is the system of record. Electron SQLite is an encrypted, scoped cache and durable outbox for *approved* offline operations.
4. A single React UI and component architecture serves browser and Electron renderer; desktop-specific capabilities are isolated behind a typed-by-contract JavaScript adapter.
5. The frontend does not grant authorization, calculate authoritative financial values, or finalize clinical records independently of the backend.
6. No UI/UX design system, dashboards, visual mockups, or HMS module screens are in scope for these documents. DOCUMENT #6 is explicitly deferred.
7. All status labels in these documents are **planned**, not claims of implementation or successful tests.

## Known Backend Integration Baseline

- Backend: Java Spring Boot modular monolith; PostgreSQL; HTTPS REST at `/api/v1`; OpenAPI/Swagger contract.
- Authentication: `POST /api/v1/auth/login`, `/refresh`, `/logout`, `/change-password`; short-lived access tokens and revocable refresh tokens.
- Tenant context: company, organization, branch, user. The server validates every scope and operation.
- Success envelope: `success`, `data`, `message`, `timestamp`, `requestId`.
- Error envelope: `success:false`, `error:{code,message,details}`, `timestamp`, `requestId`.
- Request correlation: `X-Request-Id`. Pagination defaults to 20 and is capped at 100 unless the live contract says otherwise.
- Clinical and financial transactions require server authority; idempotency is relevant for sensitive mutations.

**Contract verification gate:** Before coding, obtain the actual OpenAPI export and compare all names, schemas, headers, security schemes, status codes, pagination semantics, tenant selection, and optimistic-concurrency capabilities. The above is the documented baseline, not a substitute for the exported contract.

---

## 01. Executive Scope

Deliver two clients: a browser-based React application and an Electron-based Windows desktop application. Share the renderer application, business-independent components, API client contracts, validation, authentication presentation and permission helpers. Keep native storage, OS integration, update delivery and sync in desktop-only code. The backend is not part of the build scope.


## 02. Target Technology Matrix

| Layer | Selected technology | Responsibility |
|---|---|---|
| Language | JavaScript / JSX | Shared frontend source |
| Web | React + Vite | Browser client |
| Desktop | Electron + Electron Forge | Windows runtime and packaging |
| Workspace | npm Workspaces | Monorepo and dependency graph |
| HTTP | Axios | Centralized API transport |
| Server state | TanStack Query | Remote cache, queries, mutations |
| Local UI state | Context and hooks | Session presentation, branch selection, shell state |
| Navigation | React Router | Public/protected routes |
| Validation | Zod | Inputs, config and boundary validation |
| Offline store | Encrypted SQLite | Approved desktop cache and outbox |
| Tests | Vitest, React Testing Library, Playwright | Logic, components and E2E |
| Quality | ESLint, Prettier | Consistency |
| CI and distribution | GitHub Actions, Electron Forge | Validation and Windows release |
| Observability | Sentry or equivalent | Redacted diagnostics |

Select and lock mutually compatible versions; test native SQLite compatibility with the packaged Electron runtime.


## 03. System Context

```text
Browser -> Web Host -> Shared React App -> Axios -> HTTPS -> Existing Spring Boot API -> PostgreSQL
Desktop -> Electron Renderer (Shared React App) -> Axios -> HTTPS -> Existing API
Desktop -> Secure Preload -> Validated IPC -> Main Process -> Encrypted SQLite / Outbox / Sync
```
The renderer is not a privileged process. All online mutations are validated by Spring Boot. Local writes are pending until server acknowledgment.


## 04. Monorepo Layout

```text
hms-saas-frontend/
  apps/
    web/                  # Vite browser entry and deployment
    desktop/              # Electron main, preload, packaging, renderer entry
  packages/
    app/                  # Shared React app, routes, providers, feature integration
    ui/                   # Shared functional primitives; visual design deferred
    api/                  # Axios, endpoints, envelope parsing, query keys
    auth/                 # Session and permission helpers
    config/               # Validated runtime/build configuration
    validation/           # Zod schemas
    shared/               # Pure utilities, contracts
    desktop-bridge/       # Renderer-facing safe desktop adapter contract
  tests/                  # Cross-package integration and E2E
  docs/                   # Specifications and ADRs
  scripts/                 # Repeatable tooling
  .github/workflows/
  package.json
  package-lock.json
```
Do not let `packages/app`, `packages/ui`, or `packages/api` import `electron`, Node native modules or SQLite bindings.


## 05. Workspace Dependency Rules

Allowed direction: `apps/web -> packages/app -> packages/api/auth/validation/ui/shared`; `apps/desktop renderer -> packages/app`; `apps/desktop main -> desktop native services`. `packages/shared` must remain framework-independent. No circular dependencies. Use package `exports` to expose only approved entrypoints. npm workspace names and scripts must match actual package manifests.


## 06. Runtime Boundaries

**Browser:** fetches over HTTPS; no local clinical SQLite. **Renderer:** web sandbox and shared React UI; may call only approved `window.hmsDesktop` methods. **Preload:** minimal `contextBridge` API, input/output validation. **Main:** secure OS integrations, encrypted SQLite, sync orchestration, updater. **Backend:** authorization, tenant isolation, audit, clinical/financial state transitions.


## 07. Boot Sequence

```text
Load configuration -> Validate -> Initialize diagnostics -> Create API client
-> Initialize QueryClient -> Restore permitted session -> Resolve tenant/branch
-> Mount providers/router -> Render authorized application shell
```
Handle `initializing`, `authenticated`, `unauthenticated`, `expired`, `offline-restricted`, and `fatal-config-error` explicitly. No protected record should render during unresolved session restoration.


## 08. API & Contract Strategy

Use actual OpenAPI to inventory routes, request/response schemas, auth schemes, error codes, pagination, branch selection, idempotency and concurrency headers. API services should own endpoint calls; React components call query/mutation hooks. Preserve backend `requestId` and structured error codes. No automatic retry of non-idempotent operations without explicit policy.


## 09. Authentication & Session

Browser token/cookie choice must be reconciled with the deployed backend. Prefer secure HttpOnly cookies when supported; otherwise use a reviewed bearer-token strategy that minimizes persistence. Electron credentials must use OS-backed protected storage as appropriate. Implement single-flight refresh, logout cleanup, revocation handling and explicit offline-session policy. Patient portal identity remains distinct from staff.


## 10. Authorization & Multi-Tenancy

Use backend-provided roles, permissions, feature entitlements and accessible organizations/branches to drive navigation visibility. Backend remains authoritative. Scope query keys by user/company/organization/branch where data differs. On logout or scope switch, cancel requests, clear scoped caches, invalidate data, and prevent in-flight responses from repopulating the wrong scope.


## 11. Data & State Ownership

TanStack Query owns remote server state. Context/hooks own lightweight UI/session selection state. Electron encrypted SQLite owns approved local cache/outbox, never the canonical record. Avoid duplicating server state in Context or storing sensitive records in browser localStorage. Money should be represented/formatted without unsafe floating-point authority.


## 12. Offline Decision Boundary

Offline is a *per-operation capability*, not a blanket mode. Cached reads and drafts may be approved; finalizing results, payments, refunds, bed assignments, permissions and other high-risk workflows default online-only. Confirm backend support for idempotency, versioning, device registration and replay semantics before enabling any queued mutation.


## 13. Error & Recovery Policy

Normalize network, authentication, authorization, validation, not-found, conflict, rate-limit, server and offline errors. Provide retry only when safe. Keep `requestId` for support. Rendering error boundaries protect the shell; API errors are handled in hooks/services. Recovery must preserve unsynced work and avoid exposing PHI in diagnostics.


## 14. Security & Privacy Controls

HTTPS, CSP, restricted navigation, no renderer Node integration, validated IPC, encrypted desktop storage, safe credential management, sanitized monitoring, dependency audits, least-privilege updates, and tested tenant isolation. Treat all frontend-provided authorization context as untrusted at the backend.


## 15. Four Delivery Phases

| Phase | Deliverables | Exit gate |
|---|---|---|
| 01 Foundation | Windows toolchain, monorepo, React/Vite, Electron boot, shared boundaries, lint/format | Clean installs and basic builds |
| 02 Application core | OpenAPI mapping, Axios/Query, auth, RBAC, tenants, routing, Zod, errors | Contract and security integration tests |
| 03 Desktop/offline | Secure IPC, encrypted SQLite, approved cache/outbox, sync, conflict/recovery | Native packaged-app and failure-mode tests |
| 04 Production | E2E, performance, Sentry, CI, signing, installer, updates | Release and security acceptance |


## 16. Implementation Gates

For each component: record ADR/contract -> implement minimum vertical slice -> unit tests -> integration/security tests -> package smoke test where relevant -> documentation -> approval. A phase cannot be signed off with known cross-tenant leakage, lost offline operations or unreviewed credential storage.


## 17. Acceptance Evidence

Maintain a verification matrix: requirement ID, test/inspection, environment, result, build hash, reviewer, date, blocker. Required proof includes browser startup, packaged Windows startup, session expiration, branch switch isolation, offline recovery, conflict rejection, installer upgrade, and secure logging.


## 18. Excluded Work

No redesign of Spring Boot, no PostgreSQL schema work, no speculative backend endpoints, no visual design system, no dashboard design, no hospital module screen designs. If backend capabilities are absent, create a dependency/gap register and do not silently extend scope.


## 19. Final Architecture Decision

**One shared React application, two runtime adapters, one existing backend.** Keep desktop privileges isolated, data server-authoritative, and UI/UX design deferred to a future separately approved DOCUMENT #6.

---

## Final Acceptance Statement

This document is accepted only after its decisions have been reviewed against the existing backend contract, the specified checks have been executed, and evidence is recorded. Creating folders or passing a local build alone does not constitute completion.
